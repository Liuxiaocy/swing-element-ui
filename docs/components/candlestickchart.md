# CandlestickChart K 线图

OHLC 阴阳烛金融图：影线 1px + 实体矩形（最小实体高 2px，十字星/平盘烛可见），
烛宽 = 类目带宽 × 0.6（上限 16px）。涨跌色走主题 token——默认红涨绿跌
（CHINA：涨=danger、跌=success），`setColorMode` 可切国际绿涨红跌（INTERNATIONAL）；
支持 dataZoom 缩放滑块（paint/hover/类目标签三处按缩放窗口过滤，值域保持全量），
hover 类目命中显示开/高/低/收 + 涨跌幅五行 tooltip。数据模型 CandleData/Candle：
Candle 为不可变值对象（开/高/低/收，校验 high ≥ max(open, close) 且 low ≤ min(open, close)），
Candle 数不得超过类目数（每根 K 线对应一个类目）。

```java
import java.util.Arrays;

import org.swelement.chart.Candle;
import org.swelement.chart.CandleData;
import org.swelement.ui.AstCandlestickChart;

CandleData data = new CandleData(Arrays.asList("周一", "周二", "周三", "周四", "周五"));
data.add(new Candle(100, 112, 96, 108));
data.add(new Candle(108, 110, 98, 101));
data.add(new Candle(101, 118, 100, 115));
data.add(new Candle(115, 116, 104, 106));
data.add(new Candle(106, 120, 105, 118));
AstCandlestickChart chart = new AstCandlestickChart();
chart.setTitle("股价走势");
chart.setCandleData(data);
chart.setZoomEnabled(true); // dataZoom 缩放滑块
```

## CandlestickChart 方法

| 方法 | 说明 |
|---|---|
| `AstCandlestickChart()` / `AstCandlestickChart(CandleData)` | 构造，可直接传入数据集（默认隐藏图例） |
| `setCandleData(CandleData)` / `getCandleData()` | 设置数据集（挂监听，变更自动过渡动画；null = 清空并解挂监听） |
| `setColorMode(ColorMode)` / `getColorMode()` | 涨跌配色模式：`ColorMode.CHINA` 红涨绿跌（默认）/ `ColorMode.INTERNATIONAL` 绿涨红跌；null 回退 CHINA |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |
| `setZoomEnabled(boolean)` / `getZoom()` | dataZoom 缩放滑块开关；编程式缩放经 `getZoom().setRange(start, end)`（归一化 [0,1]，与滑块联动） |

## Candle 数据模型

| 方法 | 说明 |
|---|---|
| `new Candle(open, high, low, close)` | 单根不可变值对象；high ≥ max(open, close) 且 low ≤ min(open, close) 违者抛 IllegalArgumentException |
| `isBull()` | 阳线 = close ≥ open（开=收的十字星按阳线） |

## CandleData 数据集

| 方法 | 说明 |
|---|---|
| `new CandleData(List<String> categories)` | 类目绑定构造（拷贝传入 List） |
| `add(Candle)` / `addAll(List<Candle>)` | 加 K 线（超类目数抛 IllegalArgumentException），自动通知过渡动画 |
| `size()` / `get(int)` | 数量 / 按索引取（越界抛 IndexOutOfBoundsException） |
| `getCategories()` / `getCandles()` | 不可变视图 |
| `getMinLow()` / `getMaxHigh()` | 全部 Candle 的最低 low / 最高 high（空数据返回 0） |

自检：`java -ea -cp out org.swelement.ui.AstCandlestickChart`
