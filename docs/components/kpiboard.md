# KpiBoard 指标墙

组合层（`org.swelement.composite` 包）聚合组件：仪表盘「一行 N 张指标卡」场景的
一行级收敛——`KpiCardSpec` 声明的 KPI 指标卡 **N 列栅格墙**（1..6 列）。内部 =
无头 `AstCard` × N（`AstGrid` 定宽列栅格）+ 每卡一颗
[AstStatistic](statistic.md)：数值滚动动画与 sparkline 直接复用
Statistic 既有能力（读源裁定：`setValue` 400ms 滚动与 `attachSparkline` 均已
存在，无缺口）。

**组合层语义**：类名场景后缀 **Board** 属组合层封闭后缀词表（Page / Dialog /
Bar / Board / View）——单颗统计数值是 `AstStatistic` 的本职（纯展示继续用它），
多卡成墙、整板刷新生长在组合层 `AstKpiBoard`。依赖方向 composite →
ui/core/framework **单向**，由 `tools/LayerBoundaryCheck.java` 门禁断言
（全部五个包的产品代码，含全限定名内联引用）。

## 快速开始

4 列三卡起步：构造 → 链式 `addKpi` 装配：

```java
import org.swelement.composite.AstKpiBoard;
import org.swelement.ui.AstMessage;

AstKpiBoard board = new AstKpiBoard(4);      // 4 列（1..6，越界 IAE 附实际值）
board.addKpi(new AstKpiBoard.KpiCardSpec("今日产量").value(12800).unit("件")
                .trend(90, 100, 120, 118, 132).delta(12.5)
                .onClick(() -> AstMessage.success("打开产量明细")))
       .addKpi(new AstKpiBoard.KpiCardSpec("一次良率").value(99.2).unit("%").delta(-0.4))
       .addKpi(new AstKpiBoard.KpiCardSpec("设备稼动率").valueText("87%").delta(3.1));
```

构造即空态：0 卡占 [AstEmpty](empty.md)（描述复用通用键 `empty.default`
「暂无数据」），首张 `addKpi` 后进入栅格态。等高按全墙最大自然高统一
（跨行也等高，看板视觉惯例），主题切换自动重算。

## KpiCardSpec 链式 API

规格在 `addKpi` / `setKpis` 装配时**快照读取**——装配后改规格对象不回灌既有卡。

| 方法 / 构造 | 说明 |
|------|------|
| `KpiCardSpec(String title)` | 卡片标题（null 视为无标题：卡内不绘制标签行） |
| `value(double v)` | **数值模式**：走 Statistic 既有 400ms 数值滚动（0→目标起步；`Animator.setAnimationsEnabled(false)` 时立即落终值）。后设覆盖 valueText |
| `valueText(String s)` | **文本模式**：静态直显（如 "87%"、"A"、"—"），不参与滚动。后设覆盖 value。IAE：null |
| `unit(String u)` | 单位后缀（数值模式「数字 单位」、文本模式「串 单位」）。null 清除 |
| `trend(double... points)` | 趋势迷你图（复用 `AstStatistic.attachSparkline`）。null / 空数组清除 |
| `delta(double pct)` | 环比徽标（%）：正 = ▲ success 系、负 = ▼ danger 系（色向见下节）；**0 不显示** |
| `onClick(Runnable r)` | 整卡点击回调（卡片级鼠标监听 + 手型光标可供性；无回调的卡保持默认光标）。null 清除 |
| `AstKpiBoard(int columns)` | 列数 1..6（`MAX_COLUMNS = 6`，超出看板可读性的密度上限）。IAE 附实际值 |
| `addKpi(KpiCardSpec spec)` | 追加一张卡（整墙重建后生效；KPI 墙 N 小，重建成本可忽略）。链式返回 this。IAE：null |
| `getKpiCount()` | 当前卡片数（装配序规格数） |

`value` / `valueText` 二选一、**后设覆盖**：`value()` 置空 valueText 标记、
`valueText()` 覆盖回文本模式。

## delta 徽标色向（token 派生 AA）

`AstStatistic.setDelta` 既有，但其色取 `getSuccess()` / `getDanger()` 原值
token——element-light 下 #67C23A / #F56C6C 对卡底 overlaySurface(#FFFFFF)
对比度仅约 2.0:1 / 3.1:1，不满足本库最高优先级规范 WCAG 2.1 AA（≥4.5:1）。
故 KpiBoard 不走 Statistic 角标，**卡内自绘 delta 徽标行**：

- 色向仍走 token 系：`ElementTheme.ensureContrast(getSuccess()/getDanger(),
  overlaySurface, 4.5f)` 派生（与 `Theme.getDangerText()` 同一策略；dark 主题
  原值达标时原样返回）；
- ▲ / ▼ 手绘三角 + `%.1f%%` 百分数；
- **对比度断言入绘制路径**（`assertContrast` 在 `paintComponent` 内，`java -ea`
  下每帧校验）。

## setKpis（看板刷新）

整组替换：清空旧卡与规格，按新列表重建——旧卡连同其监听器 / 动画状态随卡
对象一并丢弃（无状态可直接移除，无泄漏）；空列表清空回空态。

```java
import java.util.ArrayList;
import java.util.List;
import org.swelement.composite.AstKpiBoard;

AstKpiBoard board = new AstKpiBoard(4);
board.addKpi(new AstKpiBoard.KpiCardSpec("旧指标").value(1));
List<AstKpiBoard.KpiCardSpec> next = new ArrayList<AstKpiBoard.KpiCardSpec>();
next.add(new AstKpiBoard.KpiCardSpec("产量").value(12800).unit("件").delta(8.2));
next.add(new AstKpiBoard.KpiCardSpec("稼动率").valueText("87%"));
next.add(new AstKpiBoard.KpiCardSpec("单位能耗").value(42.6).unit("kWh/件")
        .trend(45.2, 44.6, 44.1, 43.8, 43.2, 42.9));
board.setKpis(next);   // 整组替换：旧卡出树、新卡重放 400ms 滚动动画
```

IAE：list 为 null 或含 null 元素。典型刷新场景（数值随机扰动后整组替换）见
Showcase「聚合组件 → 指标墙」的「刷新数据」演示。

**读回（W11）**：`getKpis()` 返回当前规格快照（防御性副本，`setKpis` 后等值读回）。

```java
import java.util.ArrayList;
import java.util.List;
import org.swelement.composite.AstKpiBoard;

AstKpiBoard board = new AstKpiBoard(3);
List<AstKpiBoard.KpiCardSpec> specs = new ArrayList<AstKpiBoard.KpiCardSpec>();
specs.add(new AstKpiBoard.KpiCardSpec("产量").value(12800).unit("件"));
specs.add(new AstKpiBoard.KpiCardSpec("良率").value(99.2).unit("%"));
board.setKpis(specs);
int n = board.getKpis().size();   // → 2（防御性快照；清外部副本不伤内部）
```

## V1 边界

- **无 loader / 实时通道**（留档）：看板不内置数据装载与定时刷新——
  `setKpis` 整组替换已覆盖刷新场景，实时数据源由业务侧定时器 / 消息驱动后
  自行调 `setKpis`；
- `setKpis` 重建即新组件，**不重放旧卡动画**（spec 未携带动画进度可选参数，
  批三评估）；
- 同一 spec 重复 `addKpi` 会装配等价副本（spec 无身份语义）；
- 空态描述复用 `empty.default`，无本件自有 i18n 键（「较昨日」等 delta 语义
  文案不做，外部经 valueText / unit 自带）。

自检：`java -ea -cp out org.swelement.composite.AstKpiBoard`
（Showcase 演示：「聚合组件 → 指标墙」，4 列×3 卡 + 刷新数据 + 三卡点击 toast）

## 增量更新（W7 批次 B）

`updateKpi(String title, double v)` 单卡增量更新（推模式通道——`setKpis` 整组重建的
轻量补充；**缺陷修复口径**：此前单卡改值只能 `setKpis` 整墙重建、全部卡 count 从 0
重滚）：

- 按 title 定位卡（specs/cards 装配序平行，首个命中），走卡片既有 `AstStatistic.setValue`
  ——count 滚动从**当前显示值**起步（非 0），他卡不受牵连（动画不重启、无重建闪烁）；
- 未命中 title（含 null）静默 no-op；valueText 卡显示不受影响（直显通道，数值卡专用）。

```java
import org.swelement.composite.AstKpiBoard;

AstKpiBoard board = new AstKpiBoard(4);
board.addKpi(new AstKpiBoard.KpiCardSpec("产量").value(100));
board.updateKpi("产量", 108.5);   // 单卡推送：从当前显示值 100 滚向 108.5，他卡不动
board.updateKpi("不存在", 1);     // 未命中静默 no-op
```

## 单卡移除与加载态（W17-T4）

`removeKpi(String title)`——单卡增量移除：复用 `updateKpi` 的 title 定位通道（specs/cards
装配序平行、**首个命中**移除），整墙重建生效（被移除卡连同监听/动画状态随卡对象丢弃）；
**未命中（含 null）静默 no-op**；实时通道不受影响。`setLoading(boolean)`——统一加载态
（LIST 型骨架铺满本件；本件无 loader 通道，纯手动开关需显式 `setLoading(false)` 退出；
与实时通道正交——加载期间取值照常，退出即见新值）。

```java
import org.swelement.composite.AstKpiBoard;

AstKpiBoard board = new AstKpiBoard(4);
board.addKpi(new AstKpiBoard.KpiCardSpec("产量").value(12800));
board.addKpi(new AstKpiBoard.KpiCardSpec("良率").value(99.2));
board.addKpi(new AstKpiBoard.KpiCardSpec("不良率").value(0.74));
board.removeKpi("良率");       // -> getKpiCount()==2（首个命中移除）
board.removeKpi("不存在");     // 未命中 no-op（仍 2 卡）
board.removeKpi(null);         // null 同静默 no-op
board.setLoading(true);        // 骨架铺满（需显式 setLoading(false) 退出）
board.setLoading(false);
```

自检：`java -ea -cp out org.swelement.composite.AstKpiBoard`
