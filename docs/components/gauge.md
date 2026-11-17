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

## 运行时量程（W10）

`setRange` 运行时改量程：刻度标签缓存失效（下一帧按新量程重建）；当前值在新量程内保持不动，
出界则钳制到新界（按 setValue 语义从当前显示值滚动过去）。**warn/danger 阈值不随量程联动**
（数据不动——需同步请另行 `setThresholds`；量程收窄后阈值可能落在量程外，语义色分段占比随之变化）。
newMin ≥ newMax 抛 IllegalArgumentException（抛出时量程不变）。

```java
import org.swelement.ui.AstGauge;

AstGauge gauge = new AstGauge(72, 0, 100);
gauge.setThresholds(60, 85);          // 阈值 60/85（绝对值，不随量程联动）
gauge.setValue(120);                  // 出界钳制：值 → 100.0
gauge.setRange(0, 250);               // 量程切换：刻度缓存重建；值 100.0 在界内保持不动
double max = gauge.getMax();          // → 250.0
// gauge.setRange(200, 100);          // min ≥ max 抛 IAE（"min must be < max: 200.0 >= 100.0"）
```

## Gauge 方法

| 方法 | 说明 |
|---|---|
| `AstGauge(double value, double min, double max)` | 构造（min < max，否则抛 IllegalArgumentException） |
| `setValue(double)` / `getValue()` | 设值（钳制到 [min,max]，400ms 滚动过渡）/ 取目标值 |
| `setRange(double, double)` | 运行时改量程（W10：刻度缓存重建、值出界钳制；warn/danger 阈值不随量程联动；min ≥ max 抛 IAE） |
| `getMin()` / `getMax()` | 量程下/上限 |
| `setThresholds(double warn, double danger)` | 警告/危险分段点（默认区间 60% / 85% 分位） |
| `setColor(Color)` / `getColor()` | 单色模式（null = 回三段语义色） |
| `setLabel(String)` / `getLabel()` | 标签文字 |

自检：`java -ea -cp out org.swelement.ui.AstGauge`

## 表盘尺寸与中心文案（W15-T4）

`setGaugeSize(int, int)` 表盘尺寸便捷口——**等效 `setPreferredSize(new Dimension(w, h))`**
直写客户属性；坑②行为修正（随 W15 CHANGELOG 声明）：`getPreferredSize()` 现在**尊重
`isPreferredSizeSet()` 客户属性**——原实现写死 200×180 使客户 setPreferredSize 静默失效；
未设置仍回退 200×180（零变化），`setPreferredSize(null)` 即天然复位口；w/h 须正否则 IAE。
文案三件：`setDecimals(int)` 小数位（-1 = auto 内建口径，7/-2 抛 IAE）、`setUnit(String)`
单位后缀、`setValueFormatter(DoubleFunction<String>)` 自定义格式化（**全责**——设置后
decimals/unit 不参与，null 回落内建）。

```java
import org.swelement.ui.AstGauge;
import java.awt.Dimension;

AstGauge gauge = new AstGauge(30.5, 0, 100);
gauge.setGaugeSize(300, 260);                       // 等效 setPreferredSize(300×260)
Dimension d = gauge.getPreferredSize();             // -> 300×260（坑②修正后尊重客户属性）
gauge.setPreferredSize(null);                       // 复位回落 200×180
gauge.setDecimals(2);                               // 中心文案 30.50（-1 = auto）
gauge.setUnit(" km");                               // 30.50 km
gauge.setValueFormatter(new java.util.function.DoubleFunction<String>() {
    public String apply(double v) { return "Q" + (int) v; }   // formatter 全责
});
gauge.setValueFormatter(null);                      // 回落内建
