# Statistic 统计数值

label + 大数字 + 趋势角标（▲ success / ▼ danger）+ 可选迷你图的统计数值组件；
数值变更 400ms 滚动动画，数字格式默认 NumberFormat（Locale.CHINA）。

```java
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstStatistic;

AstStatistic st = new AstStatistic("总销售额", 998123.45);
st.setDelta(12.3); // >0 ▲ success、<0 ▼ danger、0 无角标
st.attachSparkline(new AstSparkline(3, 5, 4, 8));
```

## Statistic 方法

| 方法 | 说明 |
|---|---|
| `AstStatistic(String label, double value)` | 构造 |
| `setValue(double)` / `getValue()` | 设置/获取数值（400ms 滚动动画） |
| `getDisplayed()` | 当前显示值（滚动插值后） |
| `setLabel(String)` / `getLabel()` | 标签文字 |
| `setDelta(double percent)` / `clearDelta()` | 趋势角标（>0 ▲、<0 ▼、0 无角标） |
| `setFormat(java.text.Format)` / `getFormat()` | 数字格式（默认 NumberFormat） |
| `attachSparkline(AstSparkline)` / `detachSparkline()` / `hasSparkline()` | 底部迷你图挂载 |

自检：`java -ea -cp out org.swelement.ui.AstStatistic`
