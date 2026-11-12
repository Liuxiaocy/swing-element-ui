# ParetoChart 帕累托图

质量柏拉图（质量周报/不良分析标配视图）：不良类目按频次**稳定降序**柱 +
累积百分比折线（右轴**固定 0-100%** 累积刻度，帕累托行业标准）+ 80% 参考虚线
（danger 派生墨、与图表表面 ≥3:1）+ 右端 "80%" 标签。hover 命中最近柱顶中心
（12px 内）显示类目名、频次、占比、累积% 三要素。图例"频次"与右轴标注"累积%"
经 `AstMessages` 键位 `pareto.legend.count` / `pareto.legend.cumulative`
（i18n 框架首个消费者，中英三包 18 键）。结构沿用 AstControlChart 自治先例
（paintPlot 自绘、柱墨/线墨为主题色派生墨）。

```java
import org.swelement.ui.AstParetoChart;

AstParetoChart chart = new AstParetoChart();
chart.setTitle("不良类别帕累托");
chart.setParetoData(
        new String[]{"划伤", "崩边", "沾污", "异物"},
        new double[]{42, 27, 18, 7});  // 内部稳定降序：同值保持调用序
chart.getNames();                  // 排序后类目（副本）
chart.getValues();                 // 排序后频次（副本，与类目同序）
chart.getCumulativePercents();     // 累积% 0-100（升序；合计 0 → 全 0）
```

## ParetoChart 方法

| 方法 | 说明 |
|---|---|
| `AstParetoChart()` | 构造 |
| `setParetoData(String[] names, double[] values)` | 唯一数据入口：非 null、等长、至少 1 项、值全有限且 ≥ 0（违反抛 IllegalArgumentException，消息附参数名/长度/下标与值）；内部稳定降序（同值保持调用序）+ 计算累积% |
| `getNames()` / `getValues()` | 排序后类目/频次副本（与显示同序；未设置过为 null） |
| `getCumulativePercents()` | 累积百分比副本（升序 0-100，长度 n；`cum_i = Σ_{j≤i} v_j / Σv × 100`） |
| `isParetoHover()` | 当前是否处于帕累托柱 hover 命中态 |
| `setTitle(String)` / `setLegendVisible(boolean)` / `addReferenceLine(...)` | 同 AstChart 基类（用户参考线值并入左轴值域并绘制，零基线保持） |

## 排序稳定性

同值类目保持调用顺序（稳定降序）——报告里同类频次的呈现顺序与调用方传参一致：

```java
import org.swelement.ui.AstParetoChart;

AstParetoChart chart = new AstParetoChart();
chart.setParetoData(new String[]{"A", "B", "C"}, new double[]{5, 5, 3});
chart.getNames();  // → [A, B, C]：A、B 同值 5，仍按调用序在前，C 最后
```

## 用户参考线

基类参考线 API 照常可用（左轴频次口径，值自动并入值域），与组件自绘的 80%
累积参考线互不干扰：

```java
import org.swelement.ui.AstParetoChart;

AstParetoChart chart = new AstParetoChart();
chart.setParetoData(new String[]{"划伤", "崩边", "沾污"}, new double[]{42, 27, 18});
chart.addReferenceLine(30d, "抽检上限"); // 左轴频次 30 处虚线 + 右端标签
```

## V1 边界

- 右轴为组件自绘的固定 0-100% 累积刻度；通用 series→axis 双轴机制为 V2
  （出现第二个真实双轴消费者时立项）；
- "关键少数"高亮（≤80% 累积的前 N 类自动着色）为 V2 候选；
- 多系列 Pareto 不支持（单一系列 = 频次）；
- 合计 0（全零值）为合法输入：累积% 全 0、累积线不画（线语义需非零分母），
  80% 参考线仍画；空数据（未设置）时绘图区空。

自检：`java -ea -cp out org.swelement.ui.AstParetoChart`

## 点击事件（W6 批次 B）

`AstChart` 基类统一点击回调——本组件零改动受益（基类一处覆盖 Bar/Line/Pie/Scatter/Radar/
BoxPlot/Candlestick/Waterfall/Pareto/Control 九系列图族）。注册/注销：
`addChartClickListener(AstChart.ChartClickListener)` / `removeChartClickListener(...)`。

- 派发时机：mouseReleased 左键、无拖拽（press→release 位移 <4px）且命中图元。
- 事件载荷：`ChartClickEvent#getCategory()` 命中类目（不良类别柱）/ `getSeries()` 命中
  系列（柱/累积折线各占系列槽）/ `getMouseEvent()` 原始鼠标事件——与 hover/tooltip 命中
  几何同口径。
- A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
  `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.ui.AstChart;
import org.swelement.ui.AstParetoChart;

AstParetoChart chart = new AstParetoChart();
chart.setParetoData(new String[]{"划伤", "崩边", "沾污"}, new double[]{42, 27, 18});
final AstChart.ChartClickListener onClick = new AstChart.ChartClickListener() {
    public void chartClicked(AstChart.ChartClickEvent e) {
        System.out.println("命中不良类别 " + e.getCategory() + " · 系列 " + e.getSeries());
    }
};
chart.addChartClickListener(onClick);   // onClick 须保持外部引用（A5 弱引用纪律）
```
