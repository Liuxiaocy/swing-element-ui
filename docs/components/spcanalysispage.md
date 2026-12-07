# SpcAnalysisPage SPC 质量分析工作台

组合层（`org.swelement.composite` 包）聚合组件：「灌一批样本、看图、看判异归因、看
过程能力」场景的一行级收敛。布局三区：顶控制条（AstSegmented 三段
I-MR ↔ X̄-R ↔ I）+ 主区 [AstControlChart](controlchart.md)（全能力主图：控制线 /
判异标红 / hover 归因 / 能力角标）+ 底部 AstSplit 左右分栏——左判异清单
（AstSection 标题 + [AstTable](table.md) 三列〔样本号 / 规则 / 说明〕）、右过程能力
（AstSection 标题 + [AstDescriptions](descriptions.md) 退框单列五项〔Cp / Cpk / σ̂ /
均值 μ / 违规点占比〕）。

**组合层语义**：类名场景后缀 **Page** 属组合层封闭后缀词表（Page / Dialog / Bar /
Board / View）——单张控制图是 `AstControlChart` 的本职（纯图表继续用它），「三区工作台
+ 判异归因清单 + 能力面板」的联动语义生长在组合层 `AstSpcAnalysisPage`。依赖方向
composite → ui/core/framework **单向**，由 `tools/LayerBoundaryCheck.java` 门禁断言
（全部五个包的产品代码，含全限定名内联引用）。

**统计单源纪律**：判异归因 = 底层 `getViolations()` 逐点经
`SpcStatistics.violatedRulesAt` 单源判定（Nelson 段）+ 内建超限规则段（I-MR 比对
`movingRanges`/`mrLimits` 公开限值、X̄-R 比对 `xbarChart` 公开统计）——归因串与底层
hover 的 `violatedRuleLabel` 同式（如 "Nelson R1+MR-UCL"）；能力指数 I 模式直调
`SpcStatistics.cp/cpk`，X̄-R 子组模式按底层 `getCapabilitySummary` 同式内联
（σ̂ = R̄/d2(n) 个体口径），不另立第二套真相。

## 快速开始

灌样本 → 设规格限（可选）→ 一步到位：

```java
import java.util.ArrayList;
import java.util.List;
import org.swelement.composite.AstSpcAnalysisPage;

AstSpcAnalysisPage page = new AstSpcAnalysisPage();
page.setSamples(new double[]{
        10.02, 9.98, 10.01, 10.03, 9.99, 10.00, 10.02, 9.97, 10.01, 10.00,
        9.99, 10.03, 10.02, 9.98, 10.01, 10.00, 9.99, 10.31, 10.02, 9.98,
        10.01, 10.00, 10.02, 9.99, 10.03, 10.00, 9.98, 10.01, 10.00, 10.02});
page.setLslUsl(9.8, 10.2);      // 规格限：主图 USL/LSL 虚线参考线 + Cp/Cpk 行
List<String> stamps = new ArrayList<String>();
for (int i = 0; i < 30; i++) stamps.add(String.format("T%02d", i + 1));
page.setSampleLabels(stamps);   // 样本号列显示时间戳（缺省数字号 1..n）
```

构造即装配：顶部分段默认选中 **I**（单值模式）空数据，能力面板五项占位
（Cp/Cpk「未设置」、σ̂/均值/占比「—」）。规格限未设时 Cp/Cpk 行显示
`spcpage.spec-unset`（未设置）；已设但无定义（样本 < 2 或零变异 σ̂=0）显示「—」——
两种占位语义不同。

## API

| 方法 | 说明 |
|------|------|
| `setSamples(double[] values)` | **唯一数据入口**（透传底层）：全有限 / 子组满组校验由底层把关（IAE 透传，本件状态不动），接受后缓存快照并重算底部双面板。零变异平线为合法输入（清单空、Cp/Cpk「—」） |
| `setLslUsl(double lsl, double usl)` | 规格限：① 透传底层 `setSpecLimits`（能力角标 / 统计口径，底层参数序 (usl, lsl) 转接）；② 主图先清后加两条默认墨色虚线参考线（"USL"/"LSL"，基类 `AstChart.addReferenceLine` 公开继承——与组件控制线互不干扰）；③ 能力面板出现 Cp/Cpk 行。**重复调用清旧加新**。IAE：非有限或 usl ≤ lsl |
| `setSubgroupSize(int n)` | 子组大小（透传底层）：`0` = 回单值 I 模式、`2..10` = X̄-R 联图；成功后记忆为分段 X̄-R 入口的子组大小（默认 5），分段选中自动同步。IAE：越界 / 与 I-MR 互斥 / 样本不足满组（透传） |
| `setShowMr(boolean b)` | I-MR 联图开关（透传底层）：开 = 主图 + MR 副图，MR-UCL 超限判异并入清单。X̄-R 模式下开 MR 由底层 IAE 兜底。成功后分段选中自动同步 |
| `setViolationRules(SpcRule... rules)` | 判异规则集（Nelson 1-4 任选非空子集，varargs → 底层集合口径）：清单归因与能力面板违规占比同步重算。IAE：null 数组 / 空 / 含 null 元素 |
| `setSampleLabels(List<String> labels)` | 样本号列业务标签（时间戳 / 批次号）：按**当前模式序列源下标**取用（I / I-MR = 样本下标；X̄-R = 子组号），越界 / 未设置回退数字号 1..n。空列表 = 清除。构造快照。IAE：null 或含 null 元素（附下标） |

`SpcRule` = `org.swelement.chart.SpcStatistics.SpcRule`（R1..R4，与
AstControlChart 同源）。

## 模式切换与互斥（读源裁定）

顶部三段切换条与程序 setter 双通道：

- **程序 setter 透传**：冲突组合由底层 IAE 兜底显式声明（X̄-R 模式下
  `setShowMr(true)` 照抛、I-MR 开启时 `setSubgroupSize(n≥2)` 照抛）——调用方明确
  知道冲突；setter 成功后分段选中**自动同步**（防回环守卫，同步期分段监听不触发
  applyMode）。
- **分段切换（用户路）**：自身**先解除冲突项再落地**——I-MR ← → X̄-R 互切先复位
  对方轴（`setSubgroupSize(0)` / `setShowMr(false)`），全程无 IAE；X̄-R 分段入口
  使用的子组大小 = 最近一次 `setSubgroupSize` 设定值（默认 5，SPC 惯例）。
- **样本不足满组（N < n）**：拒绝切入 X̄-R，分段选中**回弹**原模式（AstSegmented
  无逐段禁用 API，回弹即「禁用冲突项」的等效呈现，不炸）；程序路显式
  `setSubgroupSize(2)` 仍合法切入（3 ≥ 2）。

## 规格限参考线

AstControlChart 自身无 LSL/USL 参考线 API，但基类 `AstChart.addReferenceLine(value,
label)` 公开继承可用（底层既有契约：组件控制线不占用户参考线 API）——`setLslUsl`
先 `clearReferenceLines` 再加两条默认墨色虚线（色 / 虚线形态随基类 refLineInk 主题
派生），与 CL/UCL/LCL 控制线互不干扰。重复 setLslUsl = 清旧加新；清除走
`clearSpecLimits()`（~~无对外 API，覆盖即可~~：W17-T6 已内建，详见下文「增量样本/
规格限清除/回调与透出/加载态（W17-T6）」节）。

## 底部双面板（联动收口）

`setSamples` / `setSubgroupSize` / `setShowMr` / `setViolationRules` / `setLslUsl` /
`setSampleLabels` / 模式切换**全部**经私有 `refreshPanels()` 单一出口重算：

| 面板 | 内容 | 口径 |
|------|------|------|
| 左 · 判异清单 | 三列〔样本号 / 规则 / 说明〕，**行数恒 ≡ 底层 `getViolations()`** | 规则列 = "Nelson R1[+R2…]"（`violatedRulesAt` 单源）+ "+MR-UCL"（I-MR）+ "+R-UCL"/"+R-LCL"（X̄-R），与底层 hover 归因同式；说明列 = 命中规则 i18n 说明（`spcpage.rule.*`）逐段拼接 |
| 右 · 过程能力 | 五项：Cp / Cpk / σ̂ / 均值 μ / 违规点占比 | Cp/Cpk 2 位小数、σ̂/μ 4 位（BigDecimal HALF_UP，与底层能力角标同式）；占比分母随模式 = 样本数（I / I-MR）或子组数 k（X̄-R） |

## V1 边界

- **无 loader / 实时通道**（留档）：`setSamples` 整批重灌，不增量追加；
- **不透出底层 `addCustomRule`**：自定义规则归因留后续批次；
- ~~无 `clearSpecLimits` 对外 API：重复 `setLslUsl` 覆盖即可~~：W17-T6 已内建
  （`clearSpecLimits()` 透传底层 + 参考线一并撤 + 快照复位，见下节）；
- **一页一特性**：底部不汇总多特性 / 多参数（多页并置表达）；
- i18n 前缀 `spcpage.*`（模式 / 面板标题 / 列名 / 未设置占位 / 规则说明）；
  "USL"/"LSL"/"Nelson R#"/"MR-UCL" 为 SPC 标准记号不翻译；已渲染组件不随 locale
  切换自动刷新（AstMessages 既有契约）。

自检：`java -ea -cp out org.swelement.composite.AstSpcAnalysisPage`
（Showcase 演示：「聚合组件 → SPC 分析页」，30 点含尖峰样本 + 三档样本 / 规则切换 +
规格限参考线）

## 增量样本/规格限清除/回调与透出/加载态（W17-T6）

`clearSpecLimits()`——立项 javadoc 明文留白即补：底层 `AstControlChart.clearSpecLimits`
透传（能力角标随隐）+ `setLslUsl` 加挂的 USL/LSL 参考线一并撤 + 本件快照复位（能力面板
Cp/Cpk 行回「未设置」，其余三项照常）；未设规格限时幂等。`appendSamples(double[])`——批量
追加（逐值走底层 appendSample 单通道——滚动窗口滑出/子组静默积累等既有口径一致生效；
**all-or-nothing**：null/含非有限值整批预校验 IAE 不半灌；空数组 no-op）。
`setOnViolationClicked(BiConsumer<Integer,Integer>)`——判异清单行真实点击回调：负载为
(清单行号, 违规点下标) 不可变快照（idx 与底层 getViolations 同口径——I/I-MR 模式=样本
下标、X̄-R 模式=子组下标）；仅实际点击触发。`setOnModeChanged(IntConsumer)`——模式切换
公开回调：分段切换与程序 `setShowMr`/`setSubgroupSize` 统一（仅实际变化触发；0=I-MR、
1=X̄-R、2=I；X̄-R 样本不足回弹不触发；回调清除期间基线仍追踪）。
`isShowMr()`/`getSubgroupSize()`——底层状态页级透出。`setLoading(boolean)`——统一加载态
（主图区 LIST 骨架，顶部分段与底部双面板不遮；纯手动开关）。

```java
import org.swelement.composite.AstSpcAnalysisPage;
import java.util.ArrayList;
import java.util.List;

AstSpcAnalysisPage page = new AstSpcAnalysisPage();
page.setSamples(new double[]{10.02, 9.98, 10.01, 10.03, 9.99, 10.00,
        10.02, 9.97, 10.01, 10.00, 9.99, 10.03, 10.02, 9.98, 10.01,
        10.00, 9.99, 10.31, 10.02, 9.98});
boolean mr = page.isShowMr();          // -> false（初始 I-MR 单值模式）
int sg = page.getSubgroupSize();       // -> 0（0 = 单值 I 模式）
final List<Integer> modes = new ArrayList<Integer>();
page.setOnModeChanged(new java.util.function.IntConsumer() { public void accept(int m) {
    modes.add(Integer.valueOf(m));     // 0=I-MR / 1=X̄-R / 2=I；仅实际变化触发
} });
page.setSubgroupSize(5);   // -> modes 末位 1（X̄-R）
page.setSubgroupSize(5);   // 同模式水位去重不重发
page.setSubgroupSize(0);   // -> modes 末位 2（回单值 I 模式）
page.setLslUsl(9.8, 10.2);
page.clearSpecLimits();    // 参考线撤 / 角标隐 / 面板回未设置；未设时幂等
page.appendSamples(new double[]{10.01, 10.02, 10.01, 10.03, 10.25});   // 末点超 USL -> 判异清单联动
page.setOnViolationClicked(new java.util.function.BiConsumer<Integer, Integer>() { public void accept(Integer row, Integer idx) {
    System.out.println(row + " -> " + idx);   // 清单行真实点击；(行号, 违规下标) 快照
} });
page.setLoading(true);
page.setLoading(false);
```

自检：`java -ea -cp out org.swelement.composite.AstSpcAnalysisPage`
