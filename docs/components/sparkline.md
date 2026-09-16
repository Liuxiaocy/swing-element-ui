# Sparkline 迷你图

无轴无标签的微图表，尺寸跟随组件；LINE（默认，淡面积）/ BAR 两型；
颜色默认跟随主题 primary，显式 setColor 优先；值变更 400ms 平滑过渡。
适合嵌入 AstTable 单元格或 AstStatistic 底部。

```java
import org.swelement.ui.AstSparkline;

AstSparkline sp = new AstSparkline(5, 8, 6, 11);
sp.setType(AstSparkline.SparklineType.BAR);
sp.setColor(java.awt.Color.ORANGE);
```

## Sparkline 方法

| 方法 | 说明 |
|---|---|
| `AstSparkline(double... values)` | 以初始值构造 |
| `setValues(double...)` / `getValues()` | 设置/获取数据（变更 tween 过渡） |
| `setType(SparklineType)` / `getType()` | 类型 LINE / BAR（默认 LINE） |
| `setColor(Color)` / `getColor()` | 颜色（null = 跟随主题 primary） |

自检：`java -ea -cp out org.swelement.ui.AstSparkline`
