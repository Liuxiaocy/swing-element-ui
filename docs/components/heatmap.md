# Heatmap 热力图

类目网格热力图：行 × 列值矩阵，`ColorScale` 连续着色（色标由调用方传入，示例采用
`LinearColorScale.blueGreenRed()` 三段线性预设）；`Double.NaN` 表示空格——不画、不命中、不参与极值归一。右侧垂直渐变色条图例
（上=high 色，两端标注 max/min），可选行列标题（默认开），hover 单元格 tooltip（「行名 × 列名」+ 值）。
入场 400ms 整体淡入。

```java
import java.util.Arrays;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.ui.AstHeatmap;

HeatmapData data = new HeatmapData(
        Arrays.asList("周一", "周二"),
        Arrays.asList("上午", "下午", "晚间"),
        new double[][]{{3, 8, 5}, {7, Double.NaN, 2}});
AstHeatmap heatmap = new AstHeatmap(data, LinearColorScale.blueGreenRed());
```

## HeatmapData 方法

| 方法 | 说明 |
|---|---|
| `HeatmapData(List<String> rowNames, List<String> colNames, double[][] values)` | 构造（行列名非空、values 必须为 rows × cols，否则抛 IllegalArgumentException；构造深拷贝入参） |
| `getRowNames()` / `getColNames()` | 行/列名（不可变视图） |
| `getRowCount()` / `getColCount()` | 行数/列数 |
| `getValues()` | 值矩阵深拷贝 |
| `getValue(int row, int col)` | 取值（NaN 返回 null = 空格；越界抛 IndexOutOfBoundsException） |
| `getMin()` / `getMax()` | 非空格值极值（全空格返回 0/0） |

## Heatmap 方法

| 方法 | 说明 |
|---|---|
| `AstHeatmap(HeatmapData, ColorScale)` | 构造（data/scale 为 null 抛 IllegalArgumentException） |
| `setData(HeatmapData)` | 设置数据（重放入场动画） |
| `setColorScale(ColorScale)` | 更换色标（null 抛 IllegalArgumentException） |
| `setShowHeaders(boolean)` / `isShowHeaders()` | 行列标题显隐（默认 true） |

## 色标扩展（V6）

色标由调用方传入，除线性预设外可换任意 `ColorScale` 实现：数据分布右偏（少数大值主导
线性色标分辨率）用对数感知色标；需要按分位分段观察分布用分位色标。

```java
import java.awt.Color;
import java.util.Arrays;
import org.swelement.chart.ColorScale;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LogColorScale;
import org.swelement.chart.QuantileColorScale;
import org.swelement.ui.AstHeatmap;

HeatmapData data = new HeatmapData(
        Arrays.asList("周一", "周二"),
        Arrays.asList("上午", "下午", "晚间"),
        new double[][]{{3, 8, 5}, {7, Double.NaN, 2}});

// 对数感知色标：右偏数据用对数感知色标（正值域语义；端点色对与 blueGreenRed 同款）
ColorScale logScale = new LogColorScale(new Color(0x409EFF), new Color(0xF56C6C));
AstHeatmap logHeatmap = new AstHeatmap(data, logScale);

// 分位色标：断点分段线性（colors 数 = 断点数 + 1，colors[0]@t=0、colors[i+1]@断点 i）
ColorScale qScale = new QuantileColorScale(
        new double[]{0.25d, 0.5d, 0.75d},
        new Color[]{new Color(0x409EFF), new Color(0x67C23A),
                    new Color(0xE6A23C), new Color(0xF56C6C)});
AstHeatmap qHeatmap = new AstHeatmap(data, qScale);
```

自检：`java -ea -cp out org.swelement.ui.AstHeatmap`（数据模型另见 `java -ea -cp out org.swelement.chart.HeatmapData`）

## 点击事件（W6 批次 B）

`addCellClickListener(CellClickListener)` / `removeCellClickListener(...)`：mouseReleased
左键、无拖拽（<4px）且命中已绘制格时回调 `cellClicked(row, col, value, mouseEvent)`——
行/列命中与 hover 同几何（`cellAt`，本波提 public 且改按绘制节距换算：非整除尺寸下
命中/绘制几何发散根治，hover 描边随正）；空格（NaN 槽位）与网格区外不派发。
A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
`putClientProperty` 挂事件源保持引用。

```java
import java.util.Arrays;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.ui.AstHeatmap;

HeatmapData data = new HeatmapData(
        Arrays.asList("周一", "周二"),
        Arrays.asList("上午", "下午"),
        new double[][]{{3, 8}, {7, 2}});
AstHeatmap heatmap = new AstHeatmap(data, LinearColorScale.blueGreenRed());
final AstHeatmap.CellClickListener onCell = new AstHeatmap.CellClickListener() {
    public void cellClicked(int row, int col, Double value, java.awt.event.MouseEvent e) {
        System.out.println("命中格子 [行 " + row + ", 列 " + col + "] = " + value);
    }
};
heatmap.addCellClickListener(onCell);   // onCell 须保持外部引用（A5 弱引用纪律）
```

## 增量更新（W7 批次 B）

`setValue(int row, int col, double v)` 单格增量更新（HeatmapData 不可变——深拷贝改格
后整阵替换）：

- 色阶按新 min/max 重归一（连续色阶语义）；**不走 `setData` 的 fade 入场重放**
  （增量更新不重入动画——Sparkline appendValue 绕开 tween 同款裁定）；
- NaN = 置空格（不画不命中）；±∞ 抛 IAE（模型 finite 口径）；行列越界 IOOBE（消息附
  row/col 与矩阵尺寸）；悬停中的格子值变会即时收回旧 tooltip。

```java
import java.util.Arrays;
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.ui.AstHeatmap;

HeatmapData d = new HeatmapData(Arrays.asList("周一", "周二"),
        Arrays.asList("早班", "中班"), new double[][]{{3, 8}, {7, 2}});
AstHeatmap heat = new AstHeatmap(d, LinearColorScale.blueGreenRed());
heat.setValue(0, 1, 12.5);             // 单格 8 → 12.5：色阶按新极值重归一
heat.setValue(1, 0, Double.NaN);       // NaN = 置空格（不画不命中）
```

## 固定值域与值格式化器（W16）

`setValueRange(double min, double max)`——锁定着色归一域为 `[min, max]`：单元格着色与
右侧色条 min/max 标注**同源**走 `getRangeMin()`/`getRangeMax()`（固定域下色条标注显示
固定域两端而非数据极值）；域外值归一分钳 [0,1]（不外溢色阶端点）。`clearValueRange()`
恢复按 [数据 min, 数据 max] 归一；`isValueRangeFixed()`——固定域是否生效。
`setValueFormatter(DoubleFunction<String>)`——值格式化器（`AstGauge.setValueFormatter`
同款口径）：作用于 hover 单元格 tooltip 值与色条 min/max 标注**两处**（同一 `formatValue`
单源）；null 清除回落默认 `String.valueOf`。NaN/±∞ 或 max ≤ min 抛 IAE。

```java
import org.swelement.chart.HeatmapData;
import org.swelement.chart.LinearColorScale;
import org.swelement.ui.AstHeatmap;

HeatmapData data = new HeatmapData(
        java.util.Arrays.asList("一", "二"), java.util.Arrays.asList("A", "B"),
        new double[][]{{5, 12}, {9, 16}});
AstHeatmap heat = new AstHeatmap(data, LinearColorScale.blueGreenRed());
heat.setValueRange(0, 24);
heat.getRangeMin();   // -> 0.0（固定域下界——色条标注同源）
heat.getRangeMax();   // -> 24.0
heat.clearValueRange();
heat.getRangeMin();   // -> 5.0（回落数据 min）
heat.getRangeMax();   // -> 16.0（回落数据 max）
heat.setValueFormatter(new java.util.function.DoubleFunction<String>() {
    public String apply(double v) { return "值 " + (int) v; }
});
heat.getValueFormatter().apply(12.7);   // -> "值 12"（tooltip 与色条标注同走此路）
heat.setValueFormatter(null);           // 回落 String.valueOf
```
