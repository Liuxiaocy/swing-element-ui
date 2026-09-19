# 数据可视化组件 V5 设计文档

日期：2026-09-19
状态：已批准（待实现计划）
前置：V1-V4 已合入 main（44a31cf）；V4 终审汇总的 V5 备案项 + V3 spec §12/§14 遗留收口

## 1. 背景与目标

V1-V4 已交付 14 类图表组件。V5：① 补全最后两张高阶图（Treemap 矩形树图、Sankey 桑基图）；② 框选刷选交互（与 dataZoom 构成完整交互闭环）；③ 库级横向决策五件（NaN 统一、退化域设防、zoom 消费方契约、menuGroup 常量化、selfcheck 去重）。沿用全部既有约束：JDK 8、零依赖、全自绘、`ui → chart → core` 单向依赖、动画走命名通道、WCAG AA 对比度最高优先级。

## 2. 已确认的决策记录

| 决策点 | 结论 |
|---|---|
| V5 主范围 | Treemap + Sankey + 框选刷选 + 库级五件 |
| Treemap 布局 | squarify（纵横比≈1，ECharts 同款）；纯函数类 `Squarify` |
| Sankey 布局 | 简化迭代松弛（列分层+同列排序+3-5 轮松弛）；不做力导向 |
| 框选形态 | 拖拽矩形选区 + BrushListener 回调；不做套索 |
| NaN 策略 | 模型层统一拒绝（NaN/∞ → IAE「value must be finite」）；ChartData/Series 的 null=空缺语义保留 |
| 框架扩展授权 | 沿用 V1 spec §3.1 原则 |

## 3. 库级横向批次（先行）

1. **NaN 统一拒绝**：`Candle` 构造、`BoxPlotData.add/addOutlier`、`ChartZoom.setRange`、`CalendarHeatmapData.put` 对 NaN/∞ 抛 `IllegalArgumentException("value must be finite: ...")`；`HeatmapData` 构造对 **∞** 抛 IAE（**元素级 NaN 保留**——NaN=空格是热力图特性语义）。各 selfCheck 补断言。**保留例外**：`Series`/`XYSeries` 的 null 值=空缺语义不变（折线断线是特性）；`Series.getValues()` 元素 null 同理。
2. **退化域设防**：`AstCandlestickChart.domainForTest`/`AstBoxPlotChart.domainForTest` 全等值数据时 `hi = lo + 1`（AstWaterfallChart 先例）；各补 selfCheck 断言（全等值渲染不裁 Y 轴刻度）。
3. **zoom 消费方契约**：`AstChart.supportsZoom()` 默认 false；折线/散点/K 线覆写 true；`setZoomEnabled(true)` 对 `!supportsZoom()` 抛 IAE（消息列支持组件清单）；javadoc 标注消费方清单。
4. **menuGroup 常量化**：AstChartDemo 定义 `MENU_BASIC/MENU_POLAR/MENU_STAT/MENU_HEAT/MENU_INTEGRATED` 常量，PageSpec 注册与 buildMenuBar 消费同源。
5. **selfcheck 去重**：run-checks.bat 删除步号 109/118/125 三处 `AstChartDemo --selfcheck` 重复（保留末位 133），分母 133→130 批量替换；build.bat 同步去重。

## 4. Treemap：TreemapNode + Squarify + AstTreemap

### 4.1 TreemapNode（chart 包）

```java
public final class TreemapNode {
    public static TreemapNode leaf(String name, double value)          // value > 0 且有限（IAE）
    public static TreemapNode group(String name, List<TreemapNode> children)  // children 非空非 null（IAE）；子值和即本值
    public String getName() / double getValue() / List<TreemapNode> getChildren()  // 叶子 children 为空列表
    public boolean isLeaf()
}
```

### 4.2 Squarify（chart 包纯函数）

```java
public final class Squarify {
    /** squarify 布局：返回每个叶子的矩形（x, y, w, h）与其路径（顶层子树序号链）。 */
    public static List<Rect> layout(TreemapNode root, double w, double h)   // w/h <= 0 IAE；root 值和为 0 IAE
    public static final class Rect {
        public double getX()/getY()/getW()/getH()
        public TreemapNode getNode()
        public int[] getPath()        // 每层子索引（顶层子树序号 → …），着色/下钻用
    }
}
```

算法：递归行填充——按值降序取子节点序列，逐行尝试「当前行 + 下一节点」的 最差纵横比 ≤ 当前行纵横比 则加入，否则定型当前行（沿短边排布）并继续；叶子矩形按 path 定位。selfCheck：纵横比 ≤ 2（常见树形）、面积∝值（和 = w×h）、单叶满铺、退化（单组单叶）。

### 4.3 AstTreemap（extends AstDisplayComponent）

- `AstTreemap(TreemapNode root)`；`setRoot(TreemapNode)`（null IAE）；`drillDown(int... path)` / `drillUp()`（动画 alpha 渐入 + "fade" 通道 400ms）。
- 绘制：叶子矩形（色板按 **path[0] 顶层子树序号** 着色，矩形间 1px 间隙露底色）、名称标签（矩形宽高 ≥ 2×caption 行高时显示，axisTextColor 策略）、hover 叶子 tooltip（路径名链 + 值）、点击叶子（有子节点）= drillDown。
- 非文字图形豁免对比度；标签文字 assertContrast ≥4.5。

## 5. Sankey：SankeyData + SankeyLayout + AstSankey

### 5.1 SankeyData（chart 包）

```java
public final class SankeyData {
    public void addNode(String name)                       // 重复名 IAE；null/空 IAE
    public void addLink(String src, String dst, double value)  // 节点未命中/值≤0/NaN IAE；自环 IAE
    // 无环校验：addLink 时 DFS 检测（成环 IAE "link would create a cycle"）
    public List<String> getNodes() / getLinks()            // 不可变视图；Link{src,dst,value} 不可变
    public double nodeThroughput(String name)              // 入流+出流（用于归一）
}
```

### 5.2 SankeyLayout（chart 包纯数学）

```java
public final class SankeyLayout {
    /** 布局：输出各节点 x/y（列分层 + 同列排序 + 3-5 轮重心松弛减少交叉）与每条连线宽度。 */
    public static Result layout(SankeyData data, double width, double height, double nodeWidth, double gap)
    public static final class Result {
        public Point.Double nodePosition(String name)      // 节点左上角
        public double nodeHeight(String name)              // ∝ throughput 归一
        public List<Segment> linkSegments()                // 每条连线：{sx, sy0, sy1, tx, ty0, ty1, width}（源/目标侧上下沿）
    }
}
```

列分层：无入边节点=第 0 列，其余=最长路径深度；同列排序按相邻列重心；3-5 轮松弛迭代。节点高 = `throughput / maxThroughput × (height − gaps)`，连线宽 = `value / nodeThroughput(src) × nodeHeight(src)`（流量守恒）。selfCheck：守恒（Σ入=Σ出，浮点容差）、同列无重叠、无环 IAE、单节点/单链退化。

### 5.3 AstSankey（extends AstDisplayComponent）

- `AstSankey(SankeyData data)`；`setSankeyData`（null IAE）。
- 绘制：节点矩形（色板按序）+ 节点名标签（节点右侧/左侧按列，axisTextColor）+ 连线三次贝塞尔（源右沿→目标左沿，控制点 x 取中点；源色 alpha 0.35，宽∝值）。
- hover：节点 tooltip（名称+吞吐）与连线 tooltip（src → dst： 值）；命中测试连线取 x 中点处 y 带。
- 动画："fade" 通道 400ms；非文字豁免。

## 6. 框选刷选 Brush

### 6.1 模型与基类

```java
// AstChart 新增：
public void setBrushEnabled(boolean)   // 默认 false；与 zoom 可并存（brush 拖拽期间优先于 zoom band 命中）
public boolean isBrushEnabled()
protected void fireBrushSelected(List<Integer> indices, List<double[]> points)  // 子类回调入口
public void addBrushListener/removeBrushListener(BrushListener l)
public interface BrushListener {
    void brushSelected(List<Integer> pointIndices, List<double[]> selectedPoints);
    void brushCleared();   // 选区外点击清除
}
```

交互：press（plot 内、非 zoom band）→ 拖拽画选区矩形（primary alpha 0.15 填充 + 虚线 borderBase 边框）→ release 命中测试 → fireBrushSelected；选区外单击 → brushCleared。拖拽期间抑制 hover/zoom。`paintSelection(Rectangle)` 由 paintComponent 末尾绘制。

### 6.2 消费

- `AstScatterChart`：命中=选区内点（返回点索引与坐标）。
- `AstLineChart`：命中=选区覆盖的类目（返回类目索引与坐标）。

## 7. 自检与验证策略

| 层 | 内容 |
|---|---|
| 库级五件 | NaN IAE 断言（五模型）；退化域渲染；supportsZoom 拒绝；menuGroup 常量编译期保证；run-checks 步号去重后 130 项 |
| Squarify | 纵横比/面积守恒/单叶/退化 |
| SankeyLayout | 守恒/无重叠/无环 IAE/退化 |
| AstTreemap | 叶子像素/标签条件/hover 路径/下钻状态机 |
| AstSankey | 节点/连线像素/贝塞尔/hover/守恒 |
| Brush | 选区绘制/命中/清除/zoom 并存/抑制交互 |
| 反向验证 | ≥1 项（Squarify 面积守恒破坏或 Sankey 守恒破坏） |

## 8. 交付与接入清单

chart 新增（5）：`TreemapNode.java`、`Squarify.java`、`SankeyData.java`、`SankeyLayout.java`、`BrushListener.java`
ui 新增（2）：`AstTreemap.java`、`AstSankey.java`
ui 修改：`AstChart.java`（brush + supportsZoom + zoom 契约）、`AstScatterChart.java`、`AstLineChart.java`（brush 消费）、`AstCandlestickChart.java`/`AstBoxPlotChart.java`（退化域 + NaN）、`AstRadarChart` 等模型 NaN（Series 除外）
demo：三新页注册（treemap/sankey 页 + 散点页 brush 开关）
docs（2+）：`treemap.md`、`sankeychart.md` 新建 + README/bat/progress；库级批次进 CHANGELOG 备注或 progress 段
分支：`feature/data-visualization-v5`（切出时检查主工作区，占用即 worktree）

## 9. V6 路线图（方向性）

对数/分位色标、雷达负值产品决策、3D 图表、主题化图表色板（chartSeries 用户可覆写 API）。

## 10. 风险与开放问题

| 风险/开放项 | 处置 |
|---|---|
| Sankey 松弛算法在稠密图上的交叉数 | 3-5 轮迭代 + 同列排序已消大部分；极致美观非目标（spec 定位 Swing 组件库）；实现期以 Demo 样本目检 |
| Squarify 退化（值悬殊 10000:1）纵比超 2 | 断言放宽为「常见树形 ≤2」；极端树不保证（文档注明） |
| brush 与 zoom 并存的交互歧义 | brush 拖拽期间优先（press 判定顺序）；spec §6 已定 |
| NaN 拒绝对既有用户代码的破坏性 | 语义属「错误提前暴露」；CHANGELOG/progress 注明破坏性变更清单 |
