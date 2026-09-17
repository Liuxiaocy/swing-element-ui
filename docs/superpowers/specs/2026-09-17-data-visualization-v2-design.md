# 数据可视化组件 V2 设计文档

日期：2026-09-17
状态：已批准（待实现计划）
前置：V1 spec（2026-09-17-data-visualization-components-design.md）§12 路线图收窄后的子项目；V1 已合入 main（83ff4a2）

## 1. 背景与目标

V1 已交付直角坐标系三图与轻量统计组件。V2 新增极坐标家族（雷达/仪表盘）、XY 散点图，并完成 V1 头号遗留集成点（AstTable 嵌入 Sparkline）。沿用全部既有约束：JDK 8、零依赖、全自绘、`ui → chart → core` 单向依赖、动画走命名通道、WCAG AA 对比度最高优先级。

## 2. 已确认的决策记录

| 决策点 | 结论 |
|---|---|
| V2 范围 | 雷达 + 仪表盘 + 散点 + AstTable 嵌入 Sparkline；漏斗/热力图延后 |
| 饼图引导线标签 | 延后 V3 |
| V1 遗留搭车 | 饼图负值 clamp-0、AstStatistic 按内容测宽，共两项 |
| 极坐标引擎形态 | 轻量数学类 PolarCoord，不做共同组件基类（雷达/仪表盘视觉形态差异大，共享仅角度数学） |
| 散点数据模型 | 新建镜像风格 XYSeries/XYChartData；AstScatterChart 走 setXYData + 覆写 legendItems（T7 特化路线推广），不改 ChartData |
| 仪表盘归属 | AstGauge extends AstDisplayComponent 独立轻量（单值指标无系列/图例/tooltip） |
| 框架扩展授权 | 沿用 V1 spec §3.1 原则（新增 core/framework 设施或非破坏性扩展可直接做，破坏性变更单独评审） |

## 3. 总体架构

```
org.swelement.chart      新增：PolarCoord（极角数学）、XYSeries / XYChartData（XY 点集模型）
org.swelement.ui         新增：AstRadarChart / AstScatterChart / AstGauge
                         修改：AstTableColumn（renderer 注入口，若缺）、AstPieChart（负值 clamp）、AstStatistic（按内容测宽）
org.swelement.demo       扩展：AstChartDemo（雷达/仪表盘/散点面板 + 表格趋势列）
```

依赖方向不变：`ui → chart → core`。AstRadarChart/AstScatterChart extends AstChart（复用布局/动画通道/hover/tooltip/图例框架）；AstGauge extends AstDisplayComponent。

## 4. 极坐标引擎 PolarCoord

```java
public final class PolarCoord {
    public PolarCoord(int axisCount)              // axisCount < 1 抛 IllegalArgumentException
    public int getAxisCount()
    public double axisAngle(int axisIndex)        // 图表角：12 点钟=0°，顺时针；i 越界抛 IndexOutOfBoundsException
    public static double[] toCartesian(double cx, double cy, double r, double angleDeg)
                                                  // 图表角→屏幕坐标：x = cx + r·sin(θ)，y = cy − r·cos(θ)
}
```

纯数学、无 Swing 依赖；selfCheck 断言角度单调性、首轴 0°、三角恒等（|点| = r）、N=1/6/12 具体值。

## 5. AstRadarChart（extends AstChart）

- 数据：现有 `ChartData`——类目=维度名、系列=对象在各维度的值。**零新模型**；setChartData/图例/tween/hover 通道全走基类。
- 值域：每维默认取「可见系列该维最大值」向上 nice（复用 LinearScale.niceTicks 生成 0→max 的环档）；`setMax(double)` 可全局锁定（非法值抛 IllegalArgumentException）。
- 绘制：N 边同心网格（默认 `GRID_RINGS = 4`，borderLighter）+ 轴线（borderLighter）+ 维度标签（`axisTextColor` 语义，见 V1 裁定）+ 系列多边形（顶点 = PolarCoord(axis i) 方向、半径 = 归一值×R；`withAlpha(系列色, 0.15)` 填充 + 2px 描边）；点标记仅 hover 维度显示（r=4）。
- 动画：入场半径 × enterP；tween/图例/hover 走基类通道。
- hover：命中最近维度（按鼠标角）→ tooltip「维度名标题 + 各可见系列值行」；hoverSeries 传绝对系列索引（V1 语义）。
- 网格档位标签：每环数值沿第一轴标注（caption 字体、axisTextColor）；V2 全环标注，紧凑回退（空间不足时只标最外环）留 V3。

## 6. XY 散点：XYSeries / XYChartData / AstScatterChart

### 6.1 数据模型（chart 包，镜像 Series/ChartData 风格）

```java
public final class XYSeries {
    public XYSeries(String name, double[]... points)        // 每点 {x,y} 或 {x,y,size}
    public XYSeries(String name, List<double[]> points)
    // name 非空（null 抛 IllegalArgumentException）；points 元素长度 2 或 3，其他长度抛 IllegalArgumentException
    public List<double[]> getPoints()                        // 不可变视图（防御性拷贝入参）
    public void setPoints(double[]... points)
    public boolean isVisible() / setVisible(boolean)
    public Color getOverrideColor() / setOverrideColor(Color)
}
public final class XYChartData {
    // addXYSeries/removeXYSeries/clear/getXYSeries/getSeriesCount/addListener/removeListener
    // listener 与 ChartData.ChartDataListener 同签名：dataChanged()
}
```

### 6.2 AstScatterChart（extends AstChart）

- `setXYData(XYChartData)`（null 允许=清空；挂 listener → tween 通道）；X/Y 双值轴：niceTicks + 横竖网格线 + 轴端刻度文字（axisTextColor）；`setAxisLabels(String xLabel, String yLabel)` 可选轴名（Y 轴名旋转 90° 绘制）。
- 点：系列色实心圆 r=4（`POINT_R = 4`）；`setBubbleEnabled(true)` 时 size 维度映射半径 [4,14]（`BUBBLE_MIN/BUBBLE_MAX`，size 缺省点保持 r=4）；空系列/空点集安全。
- 域：各轴取可见点集 min/max ±8% padding（复用 V1 LinearScale；极值相等时 ±|v|×0.1+1 对称外扩，同 AstLineChart 先例）。
- 动画：入场整体 alpha 渐入（enter 通道）；数据变更走 tween 通道对点坐标插值（同长度时逐点 lerp，长度变化直接落终值）。
- hover：最近点命中（欧氏距离 ≤ `HIT_R = 12`）→ tooltip「系列名标题 + x/y(/size) 值行」；图例 = 系列（覆写 legendItems，onToggle 切换 XYSeries.visible，复用基类 startLegendFade）。

## 7. AstGauge（extends AstDisplayComponent）

- `AstGauge(double value, double min, double max)`（min ≥ max 抛 IllegalArgumentException；setValue 越界钳制）；`setValue(double)` 走 "count" 通道 400ms easeOut（tweenFromValue 先于 value 赋值，同 AstStatistic 模式）。
- 几何：弧带 240°（起始角 150°，`START_ANGLE = 150f`、`SWEEP_ANGLE = 240f`，ECharts 惯例）；弧厚 `STROKE = 12`（常量带注释）。
- 色带：默认三段语义色（success/warning/danger），`setThresholds(double warn, double danger)` 配置分段点（warn < danger，非法抛 IllegalArgumentException）；`setColor(Color)` 切单色模式（null 回三段语义）。
- 指针：从圆心到值角度的细三角（textPrimary 深色指针？——用 theme().getTextSecondary()，非文字豁免对比度）；中心当前值大数字（fontTitle/textPrimary，随动画滚动显示）+ 单位/标签可选 `setLabel(String)`（caption/axisTextColor）。
- 刻度：沿弧带 5 档数值标签（LinearScale.niceTicks + axisTextColor）。
- 主题切换自适应（onThemeUpdated 重绘）；无图例无 tooltip；尺寸 `getPreferredSize` = (160, 130) 基准。

## 8. AstTable 嵌入 Sparkline

- 核对结论：AstTable 2.0 = JTable 内核（CoreTable extends JTable）+ MacCellRenderer（DefaultTableCellRenderer）。
- 注入口：`AstTableColumn.setCellRenderer(javax.swing.table.TableCellRenderer)`——透传到 CoreTable 对应列（实现期核对 AstTableColumn→CoreTable 的列映射路径；若门面已有等价 API 则只做文档化，在本 spec 实现计划阶段定案并记录）。
- 官方嵌入示例（sparkline.md 增补节 + AstChartDemo 表格趋势列面板）：

```java
// renderer 复用组件实例；setOpaque(false) 保持行底（斑马/hover）透出
DefaultTableCellRenderer sparkRenderer = new DefaultTableCellRenderer() {
    private final AstSparkline spark = new AstSparkline();
    { spark.setOpaque(false); }
    @Override
    public Component getTableCellRendererComponent(JTable t, Object value,
            boolean sel, boolean foc, int row, int col) {
        if (value instanceof double[]) spark.setValues((double[]) value);
        return spark;   // 建议：返回包一层留白边距的面板，或直接返回 spark
    }
};
column.setCellRenderer(sparkRenderer);   // 列值为 double[]（行数据直接携带数组）
```

- 行高：sparkline 建议高 24~32，嵌入列所在表行高 ≥ 32（示例中注明）。
- selfCheck：含 sparkline 列的 AstTable 离屏渲染断言（趋势列像素非空、行底色不受 renderer 影响）。

## 9. 搭车小修（V1 遗留）

1. **AstPieChart 负值 clamp-0**（T7 parked 项）：total 与 sweep 计算将 `v < 0` 按 0（Excel 同策略）；locateSlice 同口径；selfCheck 补混合符号用例断言（负值项不画、正值项角度不受影响）。
2. **AstStatistic 按内容测宽**：`getPreferredSize` 宽度改为 `max(label 宽, 数值格式化宽 + delta 角标宽, sparkline 建议宽 160) + 2×getSpaceElement()`（终审标记的 160px 固定宽截断问题）；selfCheck 断言长数值下 preferredSize 宽度增长。

## 10. 交互与动画规范（沿用 V1）

通道名：AstChart 家族 enter/tween/hover/legend（400/400/200/200ms）；AstGauge/AstStatistic 用 "count" 400ms easeOut。全局动画禁用直接落终值。hoverSeries = 绝对系列索引。axisTextColor 回退语义沿用 V1 裁定。

## 11. 可访问性与对比度

- 维度标签/刻度/单位文字：实际绘制色 assertContrast ≥ 4.5:1（四主题矩阵进基类/组件 selfCheck）。
- 系列多边形/点/弧带/指针：非文字图形，按既有惯例豁免 4.5:1；雷达填充 alpha 0.15 与描边 2px 保证可辨识。
- 全局动画禁用后图表直接落终值，信息不丢失。

## 12. 自检与验证策略

| 层 | 内容 |
|---|---|
| `chart.PolarCoord` | 角度数学（首轴 0°、单调、三角恒等、N=1/6/12 具体值、非法参数） |
| `chart.XYSeries/XYChartData` | 点长度校验、防御性拷贝、listener 计数、null 防御、不可变视图 |
| 组件 | 离屏像素断言：雷达顶点（第一维顶点在 12 点钟方向 R 处）、多边形填充色、网格环；散点数据点像素、气泡半径差异、双轴刻度；仪表盘值→指针角度数学、色带分段像素、中心数字；表格趋势列渲染 |
| 反向验证 | ≥1 项（雷达顶点或仪表盘指针角度破坏得真实 AssertionError） |
| 对比度 | §11 全部断言 + 四主题矩阵 |
| Demo | AstChartDemo --selfcheck 扩展（新组件逐一离屏 + 深色主题 + 表格趋势列） |

## 13. 交付与接入清单

新增 Java（6）：`chart/PolarCoord.java`、`chart/XYSeries.java`、`chart/XYChartData.java`、`ui/AstRadarChart.java`、`ui/AstScatterChart.java`、`ui/AstGauge.java`
修改 Java（3+）：`ui/AstTableColumn.java`（renderer 注入口，若缺）、`ui/AstPieChart.java`（clamp）、`ui/AstStatistic.java`（测宽）、`demo/AstChartDemo.java`（扩展）
文档（3+1）：`docs/components/radarchart.md`、`gauge.md`、`scatterchart.md` 新建；`sparkline.md` 增补「嵌入 AstTable」节
登记：README 组件总览 3 行 + Demo 面板说明；build.bat / run-checks.bat 接入全部新自检（步号延续单调编号）；progress.md 台账段
分支：`feature/data-visualization-v2`（自 main 切出）

## 14. V3 路线图（方向性）

饼图引导线标签；热力图（连续色标 ColorScale 基础设施 + 类目×类目网格 + 日历热力图）；漏斗图；K 线/瀑布/箱线/Treemap/Sankey；dataZoom 缩放与框选；雷达负值语义表态（多边形钳圆心/tooltip 显原值的现状需产品决策）；散点大点集（>2000）性能探针与缓存点图层；雷达多维（8/12）标签遮挡目检。

## 15. 风险与开放问题

| 风险/开放项 | 处置 |
|---|---|
| AstTableColumn → CoreTable 列映射路径未知（renderer 注入点） | 实现计划阶段核对源码定案（§8 已备案两种路径）；框架扩展授权覆盖"补注入口"情形 |
| 雷达维度标签在维度多/名称长时的遮挡 | V1 标签居中策略 + caption 字体；实现期以 6/8/12 维离屏渲染目检，遮挡严重时维度数上限或间隔标注写进实现计划 |
| 散点大点集（万级）绘制性能 | V1 先例：Path2D 单次 draw；散点点集>2000 时 fillOval 逐点成本需实测——实现期加性能探针，必要时缓存点图层（V1 spec §3.1 授权） |
| 仪表盘指针角度与色带分段边界重叠观感 | 实现期目检调校；分段边界精确角度数学进 selfCheck |
