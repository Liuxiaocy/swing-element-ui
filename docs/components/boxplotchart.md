# BoxPlotChart 箱线图

每类目一箱的五数统计图：须线 1px（端帽 4px）+ 箱体（Q1~Q3 系列色 alpha 0.15 填充 +
2px 描边）+ 中位线 2.5px + 异常点（r=3 空心圆）；箱宽 = 类目带宽 × 0.5，值域 =
数据全域（含异常点）±8% padding。hover 命中箱体/须线带（带宽 × 0.7 区域）显示
「最小值 / Q1 / 中位数 / Q3 / 最大值 / 异常点数」六行 tooltip。数据模型
BoxPlotData：类目 → 五数（min ≤ Q1 ≤ median ≤ Q3 ≤ max，违者抛
IllegalArgumentException）+ 异常点列表，极值含异常点。

```java
import org.swelement.chart.BoxPlotData;
import org.swelement.ui.AstBoxPlotChart;

BoxPlotData data = new BoxPlotData();
data.add("甲组", 12, 18, 25, 32, 40);
data.add("乙组", 8, 15, 22, 28, 36);
data.addOutlier("甲组", 55);
data.addOutlier("乙组", 2);
AstBoxPlotChart chart = new AstBoxPlotChart(data);
```

## BoxPlotChart 方法

| 方法 | 说明 |
|---|---|
| `AstBoxPlotChart()` / `AstBoxPlotChart(BoxPlotData)` | 构造，可直接传入数据集（默认隐藏图例） |
| `setBoxPlotData(BoxPlotData)` / `getBoxPlotData()` | 设置数据集（挂监听，变更自动过渡动画；null = 清空并解挂监听） |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |

## BoxPlotData 数据集

| 方法 | 说明 |
|---|---|
| `add(String category, min, q1, median, q3, max)` | 加一个类目的五数（须满足 min ≤ q1 ≤ median ≤ q3 ≤ max；同类目重复抛 IllegalArgumentException），自动通知过渡动画 |
| `addOutlier(String category, double value)` | 异常点挂到已有类目（类目未命中抛 IllegalArgumentException），自动通知 |
| `size()` / `getItem(int)` | 数量 / 按索引取 BoxItem（越界抛 IndexOutOfBoundsException） |
| `getCategories()` | 类目名不可变视图（按 add 顺序） |
| `getMin()` / `getMax()` | 全域极值（含异常点；空数据返回 0） |
| `BoxItem.getMin()/getQ1()/getMedian()/getQ3()/getMax()/getOutliers()` | 五数与异常点不可变视图读回 |

自检：`java -ea -cp out org.swelement.ui.AstBoxPlotChart`
