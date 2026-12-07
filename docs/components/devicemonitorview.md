# DeviceMonitorView 设备监控墙

组合层（`org.swelement.composite` 包）聚合组件：MES 车间「一屏看全部机台状态」场景
——`DeviceSpec` 声明的设备卡 **N 列栅格墙**（1..6 列，AstGrid 定宽列 + 等高无头
AstCard × N，0 卡占 [AstEmpty](empty.md)）。每卡 = 状态徽标（token 色圆点 +
状态文字）+ 设备名 + 指标行 + 可选趋势 [AstSparkline](sparkline.md)；卡头状态与指标值
均支持**不重建卡**的单点实时更新（`setStatus` / `updateMetric`）。

**组合层语义**：类名场景后缀 **View** 属组合层封闭后缀词表（Page / Dialog / Bar /
Board / View）——单颗统计数值 / 迷你图是 `AstStatistic` / `AstSparkline` 的本职，
多设备成墙、四态语义与实时通道生长在组合层 `AstDeviceMonitorView`。依赖方向
composite → ui/core/framework **单向**，由 `tools/LayerBoundaryCheck.java` 门禁断言（全部五个包的产品代码，
含全限定名内联引用）。

## 快速开始

3 列起步：构造 → 链式 `addDevice` 装配 → 挂整卡点击：

```java
import org.swelement.composite.AstDeviceMonitorView;
import org.swelement.composite.AstDeviceMonitorView.DeviceSpec;
import org.swelement.composite.AstDeviceMonitorView.DeviceStatus;
import org.swelement.ui.AstMessage;

AstDeviceMonitorView wall = new AstDeviceMonitorView(3);   // 3 列（1..6，越界 IAE 附值）
wall.addDevice(new DeviceSpec("CNC-01", "CNC 加工中心")
                .status(DeviceStatus.RUNNING)
                .metric("主轴负载", 62, "%").metric("油温", 41, "℃")
                .trend("主轴负载", 55, 58, 60, 62))
       .addDevice(new DeviceSpec("OVEN-02", "热处理炉").status(DeviceStatus.FAULT)
                .metric("炉温", 812, "℃"));
wall.setOnDeviceClick(id -> AstMessage.warning("请检修: " + id));   // lambda 需 Java 8+
// 实时通道：单点更新（不重建卡）
wall.updateMetric("CNC-01", "主轴负载", 63.5);
wall.setStatus("OVEN-02", DeviceStatus.IDLE);
```

## DeviceSpec 链式 API

规格在 `addDevice` / `setDevices` 装配时**快照读取**——装配后改规格不回灌既有卡。

| 方法 / 构造 | 说明 |
|------|------|
| `DeviceSpec(String id, String name)` | 设备规格：id 为**实时通道寻址键**（墙内唯一，重复装配 IAE 附 id）+ name 卡头显示。IAE：id null/空串、name null |
| `metric(String label, double value, String unit)` | 追加一项指标（可多次，声明序即卡内行序）；label 为 `updateMetric` 寻址键，**卡内唯一**（重复 IAE 附标签）。IAE：null/空串 |
| `status(DeviceStatus s)` | 状态（四态，见下节）；**不设 = 未设状态**：显示「未知」（`devicemonitor.status.unset`）、按 OFFLINE 色向处理、不计入故障数。IAE：null |
| `trend(String metricLabel, double... points)` | 指标迷你趋势：对**已声明指标**（装配期校验，未声明 IAE 附标签）。单指标卡挂为 [AstStatistic](statistic.md) 底部迷你图、多指标卡全宽铺底 40px；`updateMetric` 命中该指标时尾追（滑窗上限 `MAX_TREND_POINTS = 40`，超限丢最旧）。null / 空数组清除 |
| `AstDeviceMonitorView(int columns)` | 列数 1..6（`MAX_COLUMNS = 6`）。IAE 附实际值 |
| `addDevice(DeviceSpec spec)` | 追加一张卡（整墙重建后生效；监控墙 N 小，重建成本可忽略）。链式返回 this。IAE：null / id 重复 / trend 引用未声明指标 |
| `setDevices(List<DeviceSpec> list)` | **整组替换**（监控墙刷新场景）：清空旧卡按新列表重建——旧卡连同监听器 / 动画状态随卡对象一并丢弃；空列表清空回空态。IAE：null / 含 null / 内部 id 重复 |
| `getDeviceCount()` | 当前设备卡数 |

## 状态语义（四色 AA）

| 状态 | 语义 | token 色向 | 墨色 |
|------|------|------|------|
| `RUNNING` | 运行中 | `getSuccess()` 系 | AA 派生 |
| `IDLE` | 待机 | `getInfo()` 系 | AA 派生 |
| `FAULT` | 故障（计入 `getFaultCount()`） | `getDanger()` 系 | AA 派生 |
| `OFFLINE` | 离线 | `getTextSecondary()` 系 | AA 派生 |
| 未设 | 未知（spec 未调 `status()`） | 与 OFFLINE 同系 | AA 派生 |

圆点与状态文字统一取 `ElementTheme.ensureContrastMemo(token, overlaySurface, 4.5f)`
对卡底派生（AstKpiBoard DeltaBadge 同策略先例——element-light 下生 token 对白底仅
~2.0:1 不达 WCAG AA 4.5:1；dark 主题原值达标即原值）；`assertContrast` 断言**入
绘制路径**（`java -ea` 下每次绘制校验）。

## 卡内布局与指标滚动（读源裁定）

- **单指标卡内嵌 [AstStatistic](statistic.md)**：直享既有 400ms 数值滚动
  （0→目标起步；禁动画立即落终值）；trend 经 `attachSparkline` 既有能力挂载。
- **多指标卡自绘紧凑指标行（无滚动）**：一卡多指标若嵌多颗 Statistic，每颗自带
  group(24)×2 内边距 + fontLarge 大数字，卡体随指标数线性膨胀破坏监控墙紧凑性——
  改自绘行（label 左 + value/unit 右，fontSmall 档行距 SM），值更新直接落值重绘
  （留档：多指标滚动可后续评估行内 mini-Statistic）；trend 由全宽铺底 40px 的
  TrendArea 手绘转发 AstSparkline（值 tween 由其既有 400ms 通道承担）。

## 实时通道（不重建卡）

| 方法 | 说明 |
|------|------|
| `updateMetric(String deviceId, String metricLabel, double value)` | 单点更新：单指标卡走 Statistic `setValue`（400ms 滚动）、多指标卡行落值重绘；命中带 trend 的指标时尾追（滑窗 40 点）。**静默忽略**：未知设备 / 未知指标 / null——不抛不重建、原值保持（实时数据源抖动不应炸 UI） |
| `setStatus(String deviceId, DeviceStatus s)` | 状态单点更新：仅卡头重绘，`getFaultCount()` 实时增减（同状态幂等）。静默忽略未知设备 / null id。IAE：s 为 null |
| `setOnDeviceClick(Consumer<String> cb)` | 整卡点击回调（view 级，所有卡生效；参数 = 被点设备 id）。存在时各卡手型光标可供性（后设回调同步已装配卡），null 清除 |
| `getFaultCount()` | FAULT 设备实时计数（顶部汇总徽标用；rebuild 重算 + setStatus 增减） |

## V1 边界

- **FAULT 呼吸 / 脉动动画不做**（V1 静态色点；spec「可选不做」）；
- **FAULT 卡自动置顶不做**（装配序保持，spec 明示）；
- 重复 id 装配抛 IAE（设备 id 是实时通道寻址键，不允许歧义）；trend 引用未声明
  指标抛 IAE（装配期，附标签）；
- i18n 前缀 `devicemonitor.*`（状态五名〔四态 + 未设默认〕+ 空态描述）；已渲染
  组件不随 locale 切换自动刷新（AstMessages 既有契约）。

自检：`java -ea -cp out org.swelement.composite.AstDeviceMonitorView`
（Showcase 演示：「聚合组件 → 设备监控墙」，8 设备 3 列卡墙 + 四态徽标 +
800ms 实时扰动 + FAULT 卡点击 toast）

## 增量更新（W7 批次 B）

`removeDevice(String id)` 移除一张设备卡：按 id 定位规格并走 `setDevices`/`addDevice`
同一装配路径（**整墙重建**语义——监控墙 N 小，重建成本可忽略，见 addDevice javadoc）：

- 故障计数随 rebuild 重算；移到 0 卡回空态；id 随之释放（同 id 可再 `addDevice`）；
- 未命中或 null id 静默 no-op（与 setStatus/updateMetric 实时通道静默口径一致——
  数据源抖动不炸 UI）。

```java
import org.swelement.composite.AstDeviceMonitorView;

AstDeviceMonitorView wall = new AstDeviceMonitorView(3);
wall.addDevice(new AstDeviceMonitorView.DeviceSpec("OVEN-02", "热处理炉")
        .status(AstDeviceMonitorView.DeviceStatus.FAULT));
wall.removeDevice("OVEN-02");   // 摘卡整墙重建：故障计数重算；移到 0 卡回空态
wall.removeDevice("GHOST");     // 未命中静默 no-op
```
