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

## 组件级色板覆写（W16）

`setPalette(Color...)`——组件级色板覆写（本组件不继承 `AstChart`、无基类口，自建）：
槽位 = 绘制段序，超槽位循环取模同默认表；null/空参清除；元素 null 表示该槽回落主题默认
表。**主题切换后覆写仍生效**（`onThemeUpdated` 只重解析主题默认表，覆写字段不动，null 槽
随新主题回落新默认表）；优先级叙事对齐 `AstChart` 基类口径：数据级 > 组件级（本方法）>
主题默认表。`clearPalette()`——清除覆写恢复主题默认表；`isPaletteOverridden()`——覆写
是否生效。

```java
import org.swelement.chart.ChartData;
import org.swelement.chart.Series;
import org.swelement.ui.AstFunnel;

ChartData data = new ChartData(java.util.Arrays.asList("访问", "咨询", "成交"));
data.addSeries(new Series("转化", 100, 60, 30));
AstFunnel funnel = new AstFunnel(data);
funnel.setPalette(new java.awt.Color(0x00A6A6),
                  new java.awt.Color(0xE6A23C),
                  new java.awt.Color(0x67C23A));   // 三段逐槽覆写
funnel.isPaletteOverridden();                      // -> true
funnel.clearPalette();
funnel.isPaletteOverridden();                      // -> false（回落主题默认表）
```
