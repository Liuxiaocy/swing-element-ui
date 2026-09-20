# Funnel 漏斗图

居中对称梯形序列漏斗图（数据复用 ChartData：类目=阶段、第一系列值=数值，与饼图同模式）。
宽度 ∝ 归一值（末项底宽为其顶宽的 0.6），内部标签常显，hover 提亮该层；数据序即绘制序
（建议降序传入），负值/NaN 项跳过（与饼图 clamp-0 同策略）。入场 getAnimSlow() 慢档逐层错峰落下。

```java
import java.util.Arrays;
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstFunnel;

ChartData data = new ChartData(Arrays.asList("访问", "咨询", "下单"));
data.addSeries(new Series("转化", 100, 60, 30));
AstFunnel funnel = new AstFunnel(data);
```

## Funnel 方法

| 方法 | 说明 |
|---|---|
| `AstFunnel(ChartData)` | 构造（null 抛 IllegalArgumentException） |
| `setData(ChartData)` | 设置数据集（挂监听，变更自动重放入场动画） |
| `getChartData()` | 取当前数据集 |

自检：`java -ea -cp out org.swelement.ui.AstFunnel`
