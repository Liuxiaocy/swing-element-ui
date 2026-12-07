# TraceabilityView 批次追溯

组合层（`org.swelement.composite` 包）聚合组件：MES「以批次为轴，向上看这批货由
哪些来料 / 上工序层层构成」场景——上 60% **谱系树**（[AstTree](tree.md)，
根 = 中枢批次、children = upstreams 递归上溯）+ 下 40% **工序时间线**
（[AstTimeline](timeline.md)，`AstSplit` 纵向分栏）。

**组合层语义**：类名场景后缀 **View** 属组合层封闭后缀词表（Page / Dialog / Bar /
Board / View）——树与时间线是基件本职，「批次谱系上溯」的域语义（`TraceNode` /
`Kind` / 节点 → 域对象映射）生长在组合层 `AstTraceabilityView`。依赖方向
composite → ui/core/framework **单向**，由 `tools/LayerBoundaryCheck.java` 门禁断言（全部五个包的产品代码，
含全限定名内联引用）。

## 快速开始

`TraceNode` 链式上溯建谱系 → `setTrace` → `setTimeline`：

```java
import java.util.Arrays;
import org.swelement.composite.AstTraceabilityView;
import org.swelement.composite.AstTraceabilityView.Kind;
import org.swelement.composite.AstTraceabilityView.TraceNode;

TraceNode root = new TraceNode("FG-2610-118", "V6 缸体", "OP50 终检", "2026-10-01", Kind.PRODUCT)
        .upstream(new TraceNode("SF-2610-044", "缸体毛坯", "OP20 铣削", "2026-09-28", Kind.PROCESS)
                .upstream(new TraceNode("RM-2610-007", "铝合金锭 A356", null, "2026-09-26", Kind.INCOMING)))
        .upstream(new TraceNode("RM-2610-012", "主轴钢", null, "2026-09-27", Kind.INCOMING));
AstTraceabilityView view = new AstTraceabilityView();
view.setTrace(root);                                   // 上区：谱系树（根=中枢批次，构建后全展）
view.setTimeline(Arrays.asList("OP10 下料", "OP20 铣削", "OP50 终检"));  // 下区：工序时间线
TraceNode sel = view.getSelected();                    // 树内选中节点 → 域对象（null = 未选）
```

## API

### 谱系树（上区）

| 方法 | 说明 |
|------|------|
| `setTrace(TraceNode currentLot)` | 设置中枢批次：按**根 = 中枢批次、children = upstreams 递归**构建谱系树，构建后**全展**（深层上溯直接可见）；节点文案 =「批号 · 物料 · 工序[类型名]」（空段省略），树节点经 `userObject` 携带 `TraceNode`。换 trace 整体重建、旧选择随旧节点清空。IAE：null |
| `getSelected()` | 当前树内选中节点对应的域对象；未选 / 未设谱系时 null |

### 工序时间线（下区）

| 方法 | 说明 |
|------|------|
| `setTimeline(List<String> steps)` | 按工序顺序设置步骤：步骤文案逐条映射 `AstTimeline.Item`（标题 = 步骤文案、时间戳 = 序号槽「步骤 01」式、类型统一 PRIMARY），**整体重建换装**；空列表回最小高占位（`trace.timeline.empty`，非 0 高——防下区塌缩）。IAE：null / 含 null 元素 |
| `TREE_WEIGHT` | 上区占比常量（`AstSplit` 纵向 resizeWeight = 0.6，下区占其余 40%） |

### TraceNode（链式纯数据类）

| 方法 / 构造 | 说明 |
|------|------|
| `TraceNode(lot, material, process, time, kind)` | 批次号（谱系主键，非 null 且非空）/ 物料 / 工序 / 时间 / 环节类型。material / process / time 允许 null（来料节点常无工序），节点文案自动省略空段。IAE：lot null/空串、kind null |
| `upstream(TraceNode n)` | 追加一个上溯节点（来料 / 上工序），链式。IAE：null |
| `upstreams()` | 上溯节点列表（**只读活视图**——构造后 `upstream` 追加对其可见，防调用方误持快照；`add` 抛 UnsupportedOperationException） |
| `getLot()` / `getMaterial()` / `getProcess()` / `getTime()` / `getKind()` | getters（material / process / time 可 null，V1 不入节点文案） |

## Kind 语义（读源裁定）

| Kind | i18n 名 | 节点表现 |
|------|------|------|
| `INCOMING` | 来料 | 外购 / 原材料入厂环节，常无工序（文案省略工序段） |
| `PROCESS` | 工序 | 厂内加工环节 |
| `PRODUCT` | 成品 | 完工入库环节（常作谱系根 / 中枢批次） |
| `SHIPMENT` | 出货 | 发运环节 |

**Kind 区分 = 文本后缀而非渲染定制**：读源 `AstTree`——`TreeNode` 仅承载 `label`
串与自由数据 `userObject`，无逐节点渲染器 / 颜色定制 API，故 Kind 经节点文案尾部
`trace.kind.suffix`（`[{0}]`，如「RM-2610-012 · 主轴钢[来料]」）区分；时间线为
`AstTimeline` items 构造后不可变（无 setItems 通道），`setTimeline` 每次整体重建
换装，步骤类型统一 PRIMARY（步骤间无语义级差不虚构色阶）。

## V1 边界

- **上溯单向**：只做「中枢批次 → 来料 / 上工序」的反向追溯；正向追溯（这批来料
  流向哪些成品批）= 反转谱系树由业务构造（spec 明示）；
- **无图数据库查询**：谱系数据由业务侧装配（`TraceNode` 纯内存树），本件不做
  持久层 / 查询通道；
- `setTrace(null)` / `setTimeline(null)` 抛 IAE（库内域对象 setter 口径），空步骤
  列表 = 回占位（非 IAE）；
- 节点选中联动详情由外部经 `getSelected()` **拉取**（无内置详情面板、无选择监听
  API——spec「可选不做」；外部可轮询或经自建联动表达）；
- 不裹 JScrollPane（AstTree 内部 12 行自限、AstTimeline 按内容派生首选高；谱系
  上溯链通常浅 2-4 层）；大批量装配入口按库内惯例由调用方负责 EDT 线程；
- i18n 前缀 `trace.*`（Kind 四名 / 后缀 / 步骤槽随 Locale 取值，节点构建时刻
  生效，已渲染节点不自动刷新）；批号 / 工序码为业务数据不翻译。

自检：`java -ea -cp out org.swelement.composite.AstTraceabilityView`
（Showcase 演示：「聚合组件 → 批次追溯」，三层谱系 4 节点 + 五步时间线 + 节点
选择回显）

## 程序选中/清空/富时间线/加载态（W17-T5）

`setSelected(String lot)`——按批号选中树内节点（深度递归首个命中，不滚动）；`selectLot`
——定位+滚动形态（命中经 AstTree.scrollToNode 展开祖先链滚动行可见；无滚动容器时滚动
no-op、展开仍生效）；两者未命中均**静默 no-op**，null/空串 IAE。`clearTrace()`——清空谱系
回空态（**新开通道，不走 setTrace(null) IAE**：树卸载回占位、getSelected 回 null；**只清
谱系——时间线不受影响**；未设谱系调用幂等；清后 setTrace 照常重建）。
`setTimelineItems(List<AstTimeline.Item>)`——富 Item 时间线重载（**类型/时间戳由调用方
携带，本件不虚构**；`setTimeline(List)` 文案通道既有保留，两通道混用互认、共用同一
AstTimeline 实例换装；空列表回占位；null/含 null IAE）。`setLoading(boolean)`——统一加载态
（主区分栏整体 TABLE 骨架；纯手动开关）。

```java
import org.swelement.composite.AstTraceabilityView;
import org.swelement.ui.AstTimeline;
import java.util.ArrayList;
import java.util.List;

AstTraceabilityView view = new AstTraceabilityView();
AstTraceabilityView.TraceNode fg = new AstTraceabilityView.TraceNode("FG-2610-118", "缸体",
        "OP60", "2026-10-01", AstTraceabilityView.Kind.PRODUCT);
view.setTrace(fg);
view.setSelected("FG-2610-118");   // 命中 -> getSelected() 即该节点
view.setSelected("NOPE");          // 未命中静默 no-op（选择不变）
view.selectLot("FG-2610-118");     // 定位+滚动（祖先链展开）
List<AstTimeline.Item> items = new ArrayList<AstTimeline.Item>();
items.add(new AstTimeline.Item("10-01 08:00", "成品入库", AstTimeline.Type.SUCCESS));
view.setTimelineItems(items);      // 富 Item：类型/时间戳调用方携带
view.clearTrace();                 // 树回占位、选择回 null；时间线不受影响
view.clearTrace();                 // 已清幂等不炸
view.setTrace(fg);                 // 清后照常重建
```

自检：`java -ea -cp out org.swelement.composite.AstTraceabilityView`
