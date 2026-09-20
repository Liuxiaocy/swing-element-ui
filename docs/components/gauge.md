# Gauge 仪表盘

240° 弧形色带 + 指针 + 中心当前值大数字 + 刻度线与刻度数字的单值仪表盘；默认三段
语义色（success/warning/danger，阈值可配），setColor 切换单色；值变更 400ms 滚动过渡。
刻度数字位于弧带外、经边缘钳制不越出组件（长数字在 ±72° 附近不再被裁）；数字与弧带间
有径向刻度线指示对应关系。独立轻量组件（无系列/图例/tooltip），适合完成率、负载、
健康分等单值指标。

```java
import java.awt.Color;
import org.swelement.ui.AstGauge;

AstGauge gauge = new AstGauge(72, 0, 100);
gauge.setLabel("完成率");
gauge.setThresholds(60, 85);   // 可选：警告/危险分段点（钳制后须 warn < danger）
gauge.setColor(Color.ORANGE);  // 可选：单色模式（null 回三段语义色）
gauge.setValue(85);
```

## Gauge 方法

| 方法 | 说明 |
|---|---|
| `AstGauge(double value, double min, double max)` | 构造（min < max，否则抛 IllegalArgumentException） |
| `setValue(double)` / `getValue()` | 设值（钳制到 [min,max]，400ms 滚动过渡）/ 取目标值 |
| `setThresholds(double warn, double danger)` | 警告/危险分段点（默认区间 60% / 85% 分位） |
| `setColor(Color)` / `getColor()` | 单色模式（null = 回三段语义色） |
| `setLabel(String)` / `getLabel()` | 标签文字 |

自检：`java -ea -cp out org.swelement.ui.AstGauge`
