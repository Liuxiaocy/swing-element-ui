# BulletChart 子弹图

KPI 达成度的标准图式（批三十三，第 20 图）：每行一指标——**定性区间带**（弱色阶
背景）+ **实际值粗条**（primary）+ **目标值竖线标记**（danger）。制造场景：OEE /
产出 / 直通率的目标对比——比 [Gauge](gauge.md)（仪表盘）多「目标」维度、比柱状图
省空间。独立轻量组件（无系列/图例/tooltip，同 AstGauge 模式）。

```java
import org.swelement.ui.AstBulletChart;

AstBulletChart chart = new AstBulletChart(
        new AstBulletChart.BulletRow("OEE", 82.5, 85, 0, 100, 60, 80),
        new AstBulletChart.BulletRow("产出（件）", 1240, 1500, 0, 2000, 800, 1400));
chart.setUnit("%");    // 数值后缀（可空；单行场景建议并入标签）
```

## 数据契约（BulletRow，链式不可变）

`BulletRow(label, actual, target, min, max, rangeBreaks...)`：

- **标签**非空（IAE）；**min < max**（IAE）；**分界**升序且均在开区间 (min,max) 内
  （违者 IAE——构造期即拒）；
- `rangeBreaks` 把量程切成 N+1 条区间带（可空 = 单带），带色 fillBlank / fillBase
  交替（弱色阶，不抢主条视线）；
- `actual` / `target` 域外渲染时**自动钳制**到 [min,max]（与 AstGauge 同口径）。

## 几何

行高 44px；标签列 110px（超宽省略号截断）；实际条自量程下限起（量条语义）厚
14px；目标标记 2px 竖线（danger，超出带高上下各 3px）；数值文本右置（整数无
小数、非整数一位小数 + 单位后缀）；首选尺寸 460 × (行数×44 + 8)。

## BulletChart 方法

| 方法 | 说明 |
|---|---|
| `AstBulletChart(BulletRow...)` | 构造（≥1 行；null/空/含 null 元素 IAE） |
| `setRows(BulletRow...)` | 全量写入（链式）；同构造校验 |
| `getRowCount()` / `getRow(int)` | 行数 / 行（越界 IndexOutOfBoundsException） |
| `setUnit(String)` / `getUnit()` | 数值后缀（null 归一空串） |

## V1 边界

- **横向子弹**（竖向不做）；
- **无负值增量语义**（min 可为负，但条自 min 起——增量条不做）；
- **无 tooltip / 图例**（轻量口径）。

自检：`java -ea -cp out org.swelement.ui.AstBulletChart`
