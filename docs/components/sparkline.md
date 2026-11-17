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

## 嵌入 AstTable（趋势列）

趋势列的列值直接携带 `double[]`，经 `AstTable.setColumnRenderer` 注入一个复用单个
透明 `AstSparkline` 的 renderer（V2 T6 官方通道，与 `AstChartDemo` 表格趋势列同款）：

```java
import java.awt.Component;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import org.swelement.ui.AstSparkline;
import org.swelement.ui.AstTable;

AstTable table = new AstTable(new AstTable.Column[] {
        new AstTable.Column("名称", 120),
        new AstTable.Column("趋势", 140),
        new AstTable.Column("数值", 80, AstTable.Align.RIGHT),
});
table.addRow("季度销售", new double[]{3, 5, 4, 8, 7, 10, 12, 11}, 128);
table.setColumnRenderer("趋势", new DefaultTableCellRenderer() {
    private final AstSparkline spark = new AstSparkline();
    { spark.setOpaque(false); }   // 透明背景：透出行底色（斑马纹/hover/选中）
    public Component getTableCellRendererComponent(
            JTable t, Object value, boolean sel, boolean foc, int row, int col) {
        if (value instanceof double[]) spark.setValues((double[]) value);
        return spark;   // 复用同一实例，按行刷新值
    }
});
```

注意事项：

- **renderer 复用实例**：`getTableCellRendererComponent` 每次返回同一个 `AstSparkline`，
  按行 `setValues` 刷新；不要在渲染回调里每行 new。
- **`setOpaque(false)`**：sparkline 背景必须透明，行底色（斑马纹/hover/选中）才能透出。
- **冻结列限制**：注入的 renderer 只作用于滚动列绘制；冻结带
  （`AstTableColumn.Fixed.LEFT`/`RIGHT`）由表格内核专用 renderer 整带重绘、不受注入影响，
  趋势列不要设为冻结列。
- **行高**：sparkline 建议 24~32px 高，趋势列所在表行高建议 ≥32——即尺寸档位取
  `SIZE_DEFAULT`（行高 32）或 `SIZE_LARGE`（40），避免 `SIZE_SMALL`（28）。

## 增量更新（W7 批次 B）

实时数据流单值追加——`appendValue(double)` + 滚动窗口 `setMaxPoints(int)`：

- `appendValue(double)`：追加单值，超 `setMaxPoints` 窗口首部滑出（保尾部）；**不启 tween
  通道**（滚动本身即连续性，插值反致整线抖动——tweenFrom 清空，显示值直读新序列）；
  非有限值（NaN/±∞）静默跳过（`setValues` 同口径）。
- `setMaxPoints(int)` / `getMaxPoints()`：滚动窗口上限（默认 200）；现有超窗部分即刻
  滑出（保尾部）；`n < 1` 抛 IAE。

```java
import org.swelement.ui.AstSparkline;

AstSparkline sp = new AstSparkline(45.2, 45.6, 44.9, 45.3);
sp.setMaxPoints(60);        // 滚动窗口 60 点：超窗首部滑出（保尾部）
sp.appendValue(45.1);       // 追加单值，不启 tween；NaN/±∞ 跳过（监控实景见 demo「实时监控实景」页）
```

## 固定值域（W16）

`setValueRange(double min, double max)`——锁定绘制归一域为 `[min, max]`：LINE/BAR 两形态
的值→画布映射均以此为准（多序列/多实例同刻度对齐场景）。**越界值钳画布**（域外值映射点
钳至画布上下缘，不裁剪、不缩放域）；**BAR 零基线钳画布**——固定域不含 0 时零基线反算
越出画布即钳至画布缘（柱体自画布缘起算，如域 [2,10] 柱自底缘起）；自适应域的 ±1 全等值
守卫不劫持固定域（域宽即 [min, max] 原样使用）。`clearValueRange()`——清除恢复按
[数据 min, 数据 max] 自适应；`isValueRangeFixed()`——固定域是否生效。NaN/±∞ 或
max ≤ min 抛 IAE。

```java
import org.swelement.ui.AstSparkline;

AstSparkline spark = new AstSparkline(3, 5, 4, 8, 7, 10, 12, 11);
spark.setType(AstSparkline.SparklineType.BAR);
spark.setValueRange(2, 10);
spark.isValueRangeFixed();   // -> true（12/11 越上界钳顶缘，柱自底缘起算——域不含 0）
spark.clearValueRange();
spark.isValueRangeFixed();   // -> false（恢复 [3, 12] 数据自适应）
```
