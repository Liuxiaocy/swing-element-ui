# ControlChart 单值控制图

SPC 起步能力（I 图）：单值序列自动计算 I-MR 统计量（CL/UCL/LCL，σ̂ = MR̄/d₂，d₂=1.128），
组件自绘三控制线（CL 实线、UCL/LCL 虚线，danger 派生墨、与图表表面 ≥3:1）并入值域
（UCL 高于数据极值时图仍能看到线）；Nelson 1-4 判异点常显 danger 实心圆标红（整段 run
全标；规则集可配置，默认全四，见下节；自定义判异规则与 Nelson 并行判定，见下节）；
设规格限时左上角显示 Cp/Cpk 能力角标。hover 命中最近样本点（12px 内）显示
值与判异归因（"违规：Nelson R2"或"正常"）。统计内核 = `org.swelement.chart.SpcStatistics`
纯函数（零 UI 依赖，可单独复用）。

```java
import org.swelement.ui.AstControlChart;

double[] thickness = {9.98, 10.02, 10.01, 9.99, 10.03, 10.0, 9.97, 10.04, 10.01, 10.02,
        10.05, 9.99, 10.0, 10.01, 9.98, 10.02, 10.03, 10.0, 9.99, 10.01};
AstControlChart chart = new AstControlChart();
chart.setTitle("晶圆厚度 SPC");
chart.setSamples(thickness);  // 唯一数据入口：统计量与判异自动计算
chart.getControlLimits();     // {CL, UCL, LCL}
chart.getViolations();        // Nelson 1-4 判异点索引（升序）
```

## ControlChart 方法

| 方法 | 说明 |
|---|---|
| `AstControlChart()` | 构造 |
| `setSamples(double[])` | 唯一数据入口：全有限校验（NaN/±∞ 抛 IllegalArgumentException，附越界值）；内部构造 ChartData（类目 "1".."n"、单系列 "I"） |
| `getSamples()` | 当前单值样本副本（未设置过为 null） |
| `setSpecLimits(double usl, double lsl)` / `clearSpecLimits()` | Cp/Cpk 角标依据（usl ≤ lsl 或非有限抛 IllegalArgumentException；仅统计口径不绘制线） |
| `getControlLimits()` | {CL, UCL, LCL}（样本 <2 时 null） |
| `getViolations()` | 判异点索引（升序只读视图；= 启用 Nelson 规则 ∪ 自定义规则违规并集） |
| `setViolationRules(Collection<SpcRule>)` / `getViolationRules()` | 判异规则集（SPC V2，默认全四；null/空/含 null 抛 IllegalArgumentException，消息附值；标红与 hover 归因只按启用规则，见下节） |
| `addCustomRule(CustomRule)` / `removeCustomRule(String)` / `getCustomRuleIds()` | 自定义判异规则（SPC V2+，与 Nelson 并行判定；null 规则/id 为 null 或空白/重复 id 抛 IllegalArgumentException 附值，注销不存在 id 静默；id 列表为不可变快照、登记序，见下节） |
| `getCapabilitySummary()` | `"σ̂=1.5864 Cp=1.05 Cpk=1.04"` 式摘要；未设规格限/样本 <2/零变异为空串 |
| `setShowMr(boolean)` / `isShowMr()` | I-MR 联图开关（默认 false——关闭时渲染与单图逐像素一致；开启后主图下方追加 MR 副图，见下节） |
| `setTitle(String)` / `setLegendVisible(boolean)` | 同 AstChart 基类 |

## 判异口径（Nelson 1-4）

| 规则 | 判异口径 | 标注范围 |
|---|---|---|
| Nelson R1 | 单点越限：&#124;x − CL&#124; > 3σ̂ | 该点 |
| Nelson R2 | 连续 ≥9 点在中心线同侧（=CL 断链） | 整段 run 全部点 |
| Nelson R3 | 连续 ≥6 点持续上升或下降（相邻相等断链） | 整段 run 全部点 |
| Nelson R4 | 连续 ≥14 点交替上下（相邻相等断链） | 整段 run 全部点 |

多规则命中合并升序去重（hover 归因形如"违规：Nelson R2+R3"）。

## 判异规则配置（SPC V2）

不同工厂/产品采用不同判异规则集：`setViolationRules` 任选 Nelson 1-4 非空子集
（默认全四，既有用法零变化）。判异点标红与 hover 归因均只按启用规则——例如仅 R1
时连续同侧 run 不再标注、hover 只报单点越限；规则变更即重算判异并重绘：

```java
import org.swelement.ui.AstControlChart;
import org.swelement.chart.SpcStatistics.SpcRule;
import java.util.EnumSet;

AstControlChart chart = new AstControlChart();
chart.setTitle("薄膜厚度 SPC（仅 R1）");
chart.setSamples(new double[]{9.98, 10.02, 10.01, 9.99, 10.03, 10.0, 9.97, 10.04, 10.01, 10.02});
chart.setViolationRules(EnumSet.of(SpcRule.R1)); // 仅启用单点越限判异（MES 只关心超限的场合）
chart.getViolationRules();                        // 当前启用规则（不可变快照，默认全四）
```

| 规则 | 一句话口径 |
|---|---|
| `SpcRule.R1` | 单点越出 3σ̂ 即违规 |
| `SpcRule.R2` | 连续 ≥9 点中心线同侧 |
| `SpcRule.R3` | 连续 ≥6 点持续上升或下降 |
| `SpcRule.R4` | 连续 ≥14 点交替上下 |

- `null`/空集/含 null 元素 → IllegalArgumentException（消息附值）；重复元素无害；
- `getViolationRules()` 返回不可变快照（设置时快照语义，调用方集合后续变异不影响）；
- 零变异平线（σ̂=0）判异恒为空，与规则集无关（无变异无从判异）。

## 自定义判异规则（SPC V2+）

`addCustomRule` 注入 `AstControlChart.CustomRule` 谓词（Westgard 组合、行业专用判据等），
与 Nelson 规则**并行判定**：违规点 = 启用 Nelson 规则 ∪ 全部自定义规则的并集标红
（`getViolations()` 即并集口径），hover 归因 = Nelson 规则号后按**登记序**拼接自定义 id
（如 `"违规：Nelson R1+westgard-r4"`）。规则 id 登记内唯一（null/空白/重复 id 抛
IllegalArgumentException，消息附值），`removeCustomRule` 按 id 注销（不存在静默），
`getCustomRuleIds()` 返回登记序不可变快照。零变异平线（σ̂=0）降级守卫覆盖自定义规则：
平线时 Nelson 与自定义一并跳过、`violations` 不被调用，hover 报"正常"——平线判异无意义。
登记/注销/数据/规则集变更均即重算判异并重绘：

```java
import org.swelement.ui.AstControlChart;
import org.swelement.chart.SpcStatistics.SpcRule;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

AstControlChart chart = new AstControlChart();
chart.setTitle("临床化学质控（Westgard R4+R5 组合，Nelson 仅 R1）");
chart.setSamples(new double[]{5.1, 5.2, 5.3, 5.4, 5.6, 5.7, 5.8, 6.0, 6.1, 6.2,
        6.4, 6.5, 6.6, 6.8, 6.9, 7.1, 7.2, 7.3, 7.5, 7.6});
chart.setViolationRules(EnumSet.of(SpcRule.R1));
// Westgard R4（经典记号 4₁s）：连续 ≥4 点中心线同侧且都偏离超 1σ̂ → 整段 run 标注
chart.addCustomRule(new AstControlChart.CustomRule() {
    public String id() { return "westgard-r4"; }
    public List<Integer> violations(double[] v, double cl, double sigma) {
        List<Integer> out = new ArrayList<Integer>();
        for (int i = 0; i < v.length; i++) {
            double d = v[i] - cl;
            if (Math.abs(d) <= sigma) continue;
            int j = i, k = i; // 向两侧扩展同侧且超 1σ̂ 的段（成员判定，整段每点自标）
            while (j > 0 && (v[j - 1] - cl) * d > 0 && Math.abs(v[j - 1] - cl) > sigma) j--;
            while (k < v.length - 1 && (v[k + 1] - cl) * d > 0 && Math.abs(v[k + 1] - cl) > sigma) k++;
            if (k - j + 1 >= 4) out.add(i);
        }
        return out;
    }
});
// Westgard R5（经典记号 10x）：连续 ≥10 点中心线同侧（=CL 断链）→ 整段 run 标注
chart.addCustomRule(new AstControlChart.CustomRule() {
    public String id() { return "westgard-r5"; }
    public List<Integer> violations(double[] v, double cl, double sigma) {
        List<Integer> out = new ArrayList<Integer>();
        for (int i = 0; i < v.length; i++) {
            double d = v[i] - cl;
            if (d == 0) continue;
            int j = i, k = i;
            while (j > 0 && (v[j - 1] - cl) * d > 0) j--;
            while (k < v.length - 1 && (v[k + 1] - cl) * d > 0) k++;
            if (k - j + 1 >= 10) out.add(i);
        }
        return out;
    }
});
chart.getViolations();     // Nelson R1 ∪ westgard-r4 ∪ westgard-r5 的并集
chart.getCustomRuleIds();  // ["westgard-r4", "westgard-r5"]（登记序不可变快照）
chart.removeCustomRule("westgard-r5"); // 注销后标注与归因同步消退
```

注：R4/R5 为示例自拟编号（Westgard 经典记号分别为 4₁s 与 10x）；同点命中多规则时
归因按登记序拼接（如 `"westgard-r4+westgard-r5"`）。

## 规格限与用户参考线

`setSpecLimits` 只作 Cp/Cpk 统计依据、不绘制线；USL/LSL 规格线由用户经基类
`addReferenceLine` 自加（值自动并入 y 域），与组件自绘的 CL/UCL/LCL 互不干扰：

```java
import org.swelement.ui.AstControlChart;

AstControlChart chart = new AstControlChart();
chart.setSamples(new double[]{0.99, 1.01, 1.0, 1.02, 0.98, 1.01, 1.03, 1.0, 0.99, 1.02});
chart.setSpecLimits(1.05, 0.95);     // 能力角标依据
chart.addReferenceLine(1.05, "USL"); // 上规格限：用户参考线（默认 danger 派生色虚线 + 右端标签）
chart.addReferenceLine(0.95, "LSL"); // 下规格限
```

## I-MR 联图（showMr）

`setShowMr(true)` 开启 SPC 标准双图：主图（I 图，全部能力不变）高度压缩至原约 70%，
间隙 spaceSm 后下方约 22% 为 MR 副图——移动极差柱（primary 派生墨）+ MR UCL 虚线
（danger 派生墨，"MR UCL" 标签）+ 副图右上 "MR" 标注。两图共享类目 x 轴（带中心一致），
x 类目标签移至副图下方。默认关闭——`setShowMr(false)` 渲染与单图逐像素一致：

```java
import org.swelement.ui.AstControlChart;

AstControlChart chart = new AstControlChart();
chart.setTitle("晶圆厚度 SPC（I-MR）");
chart.setSamples(new double[]{9.98, 10.02, 10.01, 9.99, 10.03, 10.0, 9.97, 10.04,
        10.01, 10.02, 10.05, 9.99});
chart.setShowMr(true);  // 主图下方追加 MR 副图（移动极差柱 + D4 控制上限线）
```

口径说明：

- MR_i = |x_i − x_{i−1}| 绘制在**类目 i+1 中心**（行业惯例：极差归属后点），首类目无柱；
- MR 值域 0..max(D4×MR̄, MR 极值)×1.05；零变异（σ̂=0，全等值）时 MR 全 0、
  MR UCL 线贴副图底；
- 统计口径 = `SpcStatistics.mrLimits(v)` → {LCL, UCL} = {D3×MR̄, D4×MR̄}
  （D3=0、D4=3.267，n=2 移动极差系数；MR̄=0 容忍为 {0,0}，与 imrLimits 的
  σ̂=0 口径一致）；
- 主图 hover/判异点/能力角标/参考线能力不变（hover 命中限定主图区）；MR 副图
  V1 无 hover、无判异。

## X̄-R 子组联图（subgroupSize，SPC V2+ 兑现 2026-09-29）

`setSubgroupSize(int n)`（2..10；默认 0 = 单值 I 模式，行为与未设置逐位一致）切换为
子组均值控制图体系：主图 = 各子组均值 X̄ 折线（控制限 X̄̄ ± A2·R̄，系数表 A2/D3/D4/d2
内建 n=2..10 标准值）、副图 = 各子组极差 R 柱（UCL=D4·R̄；LCL=D3·R̄ 仅 n≥7 有效绘制
与判异），共享子组序号轴（类目 = 子组号 1..k）。

```java
AstControlChart chart = new AstControlChart();
chart.setSubgroupSize(4);   // 切 X̄-R 联图；setSubgroupSize(0) 回 I 模式（逐像素复原）
```

- **分组规则**：k=⌊N/n⌋ 满组，**末组不足 n 丢弃**（SPC 惯例）；样本不足成组（N&lt;n）
  抛 IllegalArgumentException 附值；
- **互斥（双向）**：I-MR 与 X̄-R 是两种体系——子组模式下 `setShowMr(true)` 抛 IAE、
  showMr 开启时 `setSubgroupSize(n≥2)` 对称抛 IAE；
- **判异**：X̄ 序列沿用规则集语义（Nelson/自定义对子组均值序列计算，σ_x̄=A2·R̄/3 与
  绘制限严格同口径）；R 图仅超限判异（`R-UCL`/`R-LCL` 内建规则 id，联合进 getViolations；
  纯 R 违规子组的主图点同样标红）；
- **hover**：X̄ 点四行（均值/UCL/LCL/判异归因）、R 柱三行（极差/UCL/判异，n≥7 增 LCL 行）；
- **能力角标**：子组模式 σ̂=R̄/d2(n)、μ=X̄̄；
- **零变异降级**：R̄=0 时双图限值塌缩、Nelson/自定义/R 判异一并跳过（既有口径延伸）。

## 边界说明

- I-MR 联图与 MR 判异/hover 均已入当前版本（见前两节）；**X̄-R 子组变体已兑现**
  （见上节）；联动缩放为 V2+（MR 序列仍可经 `SpcStatistics.movingRanges` 自行取用）；
- 样本须全有限（NaN/±∞ 抛 IllegalArgumentException），样本 <2 时不绘制序列且控制限为 null；
- 零变异平线（σ̂=0，如传感器平线/停线）为合法输入：判异为空（无变异无从判异）、
  控制限塌缩为 {CL, CL, CL}、能力摘要为空串，图退化为 CL 处平线（X̄-R 下 R̄=0 同口径）；
- 判异规则集可配置已入 V1（见上节）；自定义判异规则已入 V2+（见上节，Westgard 等
  规则族可经其组合，暂无内建）；每图多规则集为后续；
- 不做：规格线自动绘制、CL 线持久化选择。

自检：`java -ea -cp out org.swelement.ui.AstControlChart`

## 点击事件（W6 批次 B）

`AstChart` 基类统一点击回调——本组件零改动受益（基类一处覆盖 Bar/Line/Pie/Scatter/Radar/
BoxPlot/Candlestick/Waterfall/Pareto/Control 十系列图族，Control 经 Line 系通道）。注册/注销：
`addChartClickListener(AstChart.ChartClickListener)` / `removeChartClickListener(...)`。

- 派发时机：mouseReleased 左键、无拖拽（press→release 位移 <4px）且命中图元。
- 事件载荷：`ChartClickEvent#getCategory()` 命中样本序 / `getSeries()` 系列槽区分主图与
  MR 副图条带（与 hover 同口径）/ `getMouseEvent()` 原始鼠标事件——悬停失控点归因、
  点击下钻统计明细两不误。
- A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面字段或
  `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.ui.AstChart;
import org.swelement.ui.AstControlChart;

AstControlChart chart = new AstControlChart();
chart.setSamples(new double[]{9.98, 10.02, 10.01, 9.99, 10.03});
final AstChart.ChartClickListener onClick = new AstChart.ChartClickListener() {
    public void chartClicked(AstChart.ChartClickEvent e) {
        System.out.println("命中样本 #" + (e.getCategory() + 1) + " · 系列槽 " + e.getSeries());
    }
};
chart.addChartClickListener(onClick);   // onClick 须保持外部引用（A5 弱引用纪律）
```

## 增量更新（W7 批次 B）

SPC 在线采样——`appendSample(double)` + 滚动窗口 `setMaxSamples(int)`；**基类
`appendData` 在本组件恒抛 UOE（陷阱封闭）**：

- `appendSample(double)`：追加单样本 + 超 `setMaxSamples` 滑出首部 + 控制限按窗口重算
  （rebuild 全路径，窗口有界 O(窗口) 可接受）；非有限值抛 IAE（消息附值）。子组模式
  （`setSubgroupSize` ≥2）样本不足以成满组（&lt;n）时**静默积累不 rebuild**——控制限
  保持空、图不画，满组后 rebuild 生效（`setSamples` 是整批构造期防御语义，append 是
  运行时逐步累积语义）。
- `setMaxSamples(int)` / `getMaxSamples()`：滚动窗口上限（默认 500）；现有超窗即刻滑出
  并重算；`n < 1` 抛 IAE。
- **`appendData(String, double...)` 恒抛 `UnsupportedOperationException`**：本组件不走
  类目数据模型——基类 appendData 直改 ChartData 绕过 rebuild，控制限/判异会停留在旧
  窗口（审计缺陷#9 封闭）；异常消息指引使用 `appendSample(double)`。

```java
import org.swelement.ui.AstControlChart;

AstControlChart cc = new AstControlChart();
cc.setSamples(new double[]{12.70, 12.72, 12.69, 12.71, 12.73});
cc.setMaxSamples(120);      // 滚动窗口 120 样本：超窗滑出 + 控制限按窗口重算
cc.appendSample(12.72);     // SPC 在线采样（Timer 周期推送实景见 demo「实时监控实景」页）
// cc.appendData("x", 1.0); // 恒抛 UOE——请改用 appendSample(double)
```

## 固定控制限与违例监听（W16）

`setControlLimitsFixed(double cl, double ucl, double lcl)`——三参**精确**固定（非 nice
对齐、非窗口派生）。生效后 I 图控制限**不随** `appendSample`/`setSamples` 的滚动窗口
rebuild 重算（「限固定、数据滚动」），`getControlLimits()` 回传固定值；判异 σ 口径 =
**(UCL−CL)/3 反推**（Nelson 规则、自定义规则与 hover 归因同吃反推 σ）。仅 I 模式——
X̄-R 子组模式调用抛 IAE（fixed 在手时切子组亦 IAE，先 clear）。三参相等（σ 反推 = 0）
为合法输入，回落既有零变异降级语义（判异空）；不满足 lcl ≤ cl ≤ ucl 或非有限值抛 IAE。
能力摘要（Cp/Cpk）σ̂ 恒数据派生，MR 副图散布口径仍按窗口派生——fixed 只固定 I 图三线。
`clearControlLimitsFixed()`——清除恢复派生通道（未设时静默无操作，幂等）。
`addViolationListener(Consumer<List<Integer>>)`——判异违例索引快照监听：`appendSample`/
`setSamples` 判异后派发当前违例索引快照（升序、防御拷贝、空快照亦派发；**其余判异重算
入口不派发**——派发时机钉在两个数据入口）。A5 弱引用注册——匿名 lambda 无外部引用会被
GC 后静默失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。注销走
`removeViolationListener`（未注册时无操作）。

```java
import org.swelement.ui.AstControlChart;
import java.util.List;

AstControlChart chart = new AstControlChart();
chart.setSamples(new double[]{
        12.70, 12.72, 12.69, 12.71, 12.73, 12.74, 12.76, 12.78, 12.80, 12.77,
        12.75, 12.72, 12.71, 12.70, 12.68, 12.69, 12.71, 12.73, 12.74, 12.72,
        12.90, 12.71, 12.70, 12.69});
final java.util.function.Consumer<List<Integer>> onViolations = new java.util.function.Consumer<List<Integer>>() {
    public void accept(List<Integer> snap) {
        System.out.println("违例点：" + snap);   // 快照升序（默认 Nelson 全规则下爬升段 2..14 与越 UCL 的 20 并集）
    }
};
chart.addViolationListener(onViolations);   // onViolations 须保持外部引用（A5 弱引用纪律）
chart.setControlLimitsFixed(12.72, 12.86, 12.58);
chart.getControlLimits();                   // -> [12.72, 12.86, 12.58]（三参精确）
chart.appendSample(12.65);                  // 数据滚动（25 样本）——限仍 [12.72, 12.86, 12.58] 不重算
chart.clearControlLimitsFixed();            // 恢复派生：限随窗口重算
```

自检：`java -ea -cp out org.swelement.ui.AstControlChart`
