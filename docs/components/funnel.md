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

## 点击事件（W6 批次 B）

`addStageClickListener(Consumer<Integer>)` / `removeStageClickListener(...)`：mouseReleased
左键、无拖拽（<4px）且命中梯形段时回调段序；段间空隙/组件区外不派发；命中几何与 hover
同源 `lastLayers`。注意：负值重排后绘制段序与类目序不同（含负值数据时段按 |值| 重排），
业务侧按类目语义对齐。A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后
静默失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import java.util.Arrays;
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstFunnel;

ChartData data = new ChartData(Arrays.asList("访问", "咨询", "下单"));
data.addSeries(new Series("转化", 100, 60, 30));
AstFunnel funnel = new AstFunnel(data);
final java.util.function.Consumer<Integer> onStage = new java.util.function.Consumer<Integer>() {
    public void accept(Integer stage) {
        System.out.println("命中漏斗段 " + stage);
    }
};
funnel.addStageClickListener(onStage);   // onStage 须保持外部引用（A5 弱引用纪律）
```
