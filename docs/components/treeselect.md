# TreeSelect 树形选择

下拉弹层内嵌树形控件的层级选择组件（部门树 / 分类树 / 区域树）：触发框显示选中路径或占位文案，点击展开弹层，点选树节点后自动收起；可开启弹层顶部搜索框实时过滤。

## 基本用法

用 `Node` 树构造数据（子节点可在构造后继续 `addChild` 追加），点击触发框展开弹层，点选任意层级的节点即完成选择并收起。

```java
import org.swelement.ui.AstTreeSelect;

AstTreeSelect.Node east = new AstTreeSelect.Node("华东区");
AstTreeSelect.Node sh = new AstTreeSelect.Node("上海");
sh.addChild(new AstTreeSelect.Node("浦东"));
sh.addChild(new AstTreeSelect.Node("徐汇"));
east.addChild(sh);
east.addChild(new AstTreeSelect.Node("杭州市"));

AstTreeSelect ts = new AstTreeSelect(east);     // 空树用无参构造 + setTree
ts.setPlaceholder("请选择区域");                 // 默认占位「请选择」（i18n）
```

## 路径读写与表单集成

选中路径用 "/" 连接（含根节点），`setSelectedPath` 自根逐级按 label 匹配；任一段不匹配即清空。组件实现 `FormValueProvider` / `FormInvalidMarker`，可直接加入 `AstForm.addField` 参与校验与取值（表单值 = 选中路径）。

```java
import org.swelement.ui.AstTreeSelect;

AstTreeSelect.Node east = new AstTreeSelect.Node("华东区");
AstTreeSelect.Node sh = new AstTreeSelect.Node("上海");
sh.addChild(new AstTreeSelect.Node("浦东"));
east.addChild(sh);
AstTreeSelect ts = new AstTreeSelect(east);
ts.setSelectedPath("华东区/上海/浦东");          // 按路径设置选中
String path = ts.getSelectedPath();            // "华东区/上海/浦东"（未选为 ""）
AstTreeSelect.Node n = ts.getSelected();       // 选中模型节点（null = 未选）
Object biz = n.data;                           // Node.data 自由业务载荷
ts.setTree(new AstTreeSelect.Node("新树"));     // 替换整棵树（选中实例不在新树中会清空）
ts.clearSelection();                           // 清空，回到占位「请选择」
String form = ts.getFormValue();               // = getSelectedPath()
ts.setFormValue("华东区/上海/浦东");             // = setSelectedPath（null 按清空处理）
ts.setInvalid(true);                           // 校验失败红框（AstForm 自动调用）
```

## 可筛选（filterable）

开启后弹层顶部出现搜索框，键入实时过滤：隐藏不匹配的节点，匹配节点的祖先保持可见且自动展开；无匹配显示「无匹配数据」，清空关键词恢复全树（用户手动展开/折叠状态不受影响）。

弹层行为（2026-11-28 修复批次）：

- 筛选框**连续输入不失焦**（此前每敲一键整面板重建导致失焦，需重新点击）；打开弹层后自动聚焦
  筛选框（动画结束后）；点击树行 / 展开钮不抢焦点
- 筛选框内 ↑/↓ 移动树选中标记、←/→ 折叠/展开、Enter 选中标记节点（等价点击）
- 展开 / 折叠后弹层高度**原地同步**（此前高度只在打开时算一次）；滚动步幅 = 行高（此前 1px）；
  超长树（>12 行）滚动可达全部行（此前 AstTree 首选高度封顶 12 行，后续行永远滚不到）
- 关闭弹层自动清空筛选词与滚动位置（Esc / 外部点击 / 选定同口径），下次打开从头看起

```java
AstTreeSelect.Node east = new AstTreeSelect.Node("华东区");
AstTreeSelect.Node sh = new AstTreeSelect.Node("上海");
sh.addChild(new AstTreeSelect.Node("浦东"));
east.addChild(sh);
AstTreeSelect ts = new AstTreeSelect(east);
ts.setFilterable(true);                        // 弹层顶部搜索框实时过滤
boolean f = ts.isFilterable();
```

## 选择监听与尺寸档位

选中路径**实际变化**时触发监听器（清空回调 ""，同值重设不触发）；触发框高 40/32/28 三档，联动弹层内搜索框与树行高。触发框 hover 且有选中时出现 ×，点击清空；Esc / 点击弹层外部收起。

```java
AstTreeSelect.Node root = new AstTreeSelect.Node("华东区");
root.addChild(new AstTreeSelect.Node("上海"));
AstTreeSelect ts = new AstTreeSelect(root);
ts.setSize(AstTreeSelect.SIZE_LARGE);          // 触发框高 40 / 32 / 28（三档）
java.util.function.Consumer<String> onPath = path -> { /* 选中路径变化回调（"/" 连接） */ };   // 强引用持有（弱引用多播）
ts.addSelectionListener(onPath);               // A5 弱引用多播；旧单槽 setSelectionListener 已弃用
```

## 多选与节点可选性（W12-T4）

`setMultiple(true)` 开启多选：弹层树点击为**翻转**语义（选中⇄取消，弹层保持打开），触发框
渲染已选标签（AstTag 可关闭，点 × 移除该选中）；单选行为零变化。模式切换最小破坏：
单→多保留当前选中为集合唯一元素，多→单保留首个选中、其余丢弃，切换本身不触发任何回调。
标签单行不换行，按触发框内容区宽度排布：**放不下的尾部收成「+N」折叠标签**（N = 隐藏数，
不越出边框与右侧箭头；完整名单见触发框 tooltip 与弹层树），宽度足够时全部显示。

- **集合写读**：`setSelectedNodes(Collection<Node>)` 按节点实例替换选中集（null / 空集合清空；
  不可选节点被剔除；重复项按实例去重）；`getSelectedNodes()` 回选中集合快照（选中序拷贝）。
- **节点禁用**：`Node.setDisabled(true)` 禁用节点——弹层点击与程序写入口均在选中写点单点收口
  拒绝（不入选）；**既有选中不因禁用变更回退**。弹层树里该行**静音显示**（标签用占位灰、
  不参与 hover 高亮、点击标签区无动作；展开钮照常可点——禁用的分支节点其子级可能可选；
  键盘导航绕开：↑↓ 跳过、→ 落到首个可选子节点、← 回到最近的可选祖先），运行时切换即时刷新。
- **可选谓词**：`setNodeSelectable(Predicate<Node>)`——test 返回 false 的节点不可选（与禁用
  叠加判定，任一拒绝即不可选），在弹层树里同样静音显示；谓词/禁用变更**不回退**既有选中，
  仅新写入口被拒；`getNodeSelectable()` 读回（未设置为 null）。
- **集合回调**：`addNodesSelectionListener(Consumer<List<Node>>)`（A5 弱引用多播）——集合
  实际变化才回调，载荷为选中集合快照；**仅多选触发**（单选路径回调通道不变——
  `addSelectionListener` 的路径口径；多选模式下路径回调静默，单路径载荷语义歧义）。
- **表单值口径**：多选下 `getSelectedPath()` / `getFormValue()` 为各选中
  节点路径用**逗号连接**——节点 label 含逗号时该串无法无损拆分回填（AstSelect 同口径既有
  局限）。程序回填按意图选口（探针实证口径）：**并入选中**用 `setSelectedPath`
  （多选下为并入，不移除既有选中）；**整体替换**用 `setSelectedNodes` 或 `setFormValue`
  （两者均为替换语义——以给定集合/可解析段为准重建选中集）。

```java
import org.swelement.ui.AstTreeSelect;
import java.util.Arrays;

AstTreeSelect.Node east = new AstTreeSelect.Node("华东区");
AstTreeSelect.Node sh = new AstTreeSelect.Node("上海");
AstTreeSelect.Node pudong = new AstTreeSelect.Node("浦东");
AstTreeSelect.Node xuhui = new AstTreeSelect.Node("徐汇");
xuhui.setDisabled(true);                      // 禁用：不可选（弹层里静音显示、点击无动作）
sh.addChild(pudong);
sh.addChild(xuhui);
east.addChild(sh);
east.addChild(new AstTreeSelect.Node("杭州市"));

AstTreeSelect ts = new AstTreeSelect(east);
ts.setMultiple(true);                          // 多选：翻转语义 + 标签流
ts.setNodeSelectable(n -> n != east);          // 谓词拒根节点（可选）
ts.setSelectedNodes(Arrays.asList(pudong, sh, xuhui));  // 实例写入：禁用的徐汇被剔除
java.util.List<AstTreeSelect.Node> sel = ts.getSelectedNodes();  // [浦东, 上海]
// 强引用持有（A5 弱引用多播）
final java.util.function.Consumer<java.util.List<AstTreeSelect.Node>> onNodes =
        nodes -> System.out.println("选中 " + nodes.size() + " 项");
ts.addNodesSelectionListener(onNodes);         // 仅多选触发；removeNodesSelectionListener 注销
String form = ts.getFormValue();               // 多选 = 各选中路径逗号连接
```

## 与级联选择器的差异

`AstCascader` 为多列并排面板逐级导航（省→市→区逐列展开，适合层级固定、逐级浏览）；`AstTreeSelect` 为单面板内嵌整棵树（展开/折叠自由，任意层级节点可直接点选，支持关键词过滤，适合部门树 / 分类树等深层级、按名检索的场景）。

## TreeSelect 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| filterable | 弹层顶部搜索框实时过滤 | boolean | — | false |
| placeholder | 占位符文本 | String | — | 「请选择」（i18n） |
| sizeTier | 触发框尺寸档位 | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## 键盘操作（W11）

- **闭合态展开键**：聚焦触发框后 **↓ / Enter / Space** 直接展开树弹层（此前闭合态无键
  响应系审计缺陷，W11-T2 修复）；
- **弹层键位**：↑/↓ 移动、Enter 选中、Esc 关闭、输入过滤（既有，不变；开态 Space/↓ 不
  二次开关弹层）。

## TreeSelect 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstTreeSelect | 创建空树选择器（后续 setTree 装载） | — | 构造器 |
| AstTreeSelect | 创建并装载根节点（null 抛 IAE） | Node root | 构造器 |
| setTree | 替换树数据（选中实例不在新树中清空；null 抛 IAE） | Node root | void |
| getSelected | 选中模型节点（null = 未选） | — | Node |
| getSelectedPath | 选中路径（"根/父/子"，"/" 分隔；未选为 ""） | — | String |
| setSelectedPath | 按路径设置选中（不匹配清空；null 抛 IAE） | String path | void |
| clearSelection | 清空选中，回到占位符 | — | void |
| showPopup | 程序化展开弹层（W11 公开；已展开无操作） | — | void |
| hidePopup | 程序化关闭弹层（W11 公开；已关闭无操作） | — | void |
| isPopupVisible | 弹层是否展开（W11 公开） | — | boolean |
| setFilterable | 开启/关闭弹层搜索框实时过滤 | boolean filterable | void |
| isFilterable | 是否开启筛选 | — | boolean |
| setPlaceholder | 设置占位符（null 抛 IAE） | String s | void |
| getPlaceholder | 占位符文本（i18n 回落「请选择」） | — | String |
| setMultiple / isMultiple | 多选开关（W12-T4）：翻转语义点选 + 触发框标签流；切换保留选中（单→多留唯一元素 / 多→单留首个），不触发回调 | boolean m / — | void / boolean |
| setSelectedNodes | 按节点实例集合设置选中（W12-T4 替换语义）：null/空清空、不可选节点剔除、实例去重；集合实际变化走多选回调 | Collection&lt;Node&gt; nodes | void |
| getSelectedNodes | 选中集合快照（选中序拷贝；单选模式 0 或 1 个元素） | — | List&lt;Node&gt; |
| setNodeSelectable / getNodeSelectable | 可选谓词（W12-T4）：test=false 不可选（与 Node.disabled 叠加判定）；变更不回退既有选中；null 恢复全可选 / 读回（未设置为 null） | Predicate&lt;Node&gt; p / — | void / Predicate&lt;Node&gt; |
| addNodesSelectionListener | 注册多选变化监听（W12-T4，A5 弱引用多播）：**仅多选触发**——集合实际变化才回调（集合快照）；单选路径回调通道不变；add(null) 抛 IAE | Consumer&lt;List&lt;Node&gt;&gt; l | void |
| removeNodesSelectionListener | 注销多选变化监听（null/未注册无操作） | Consumer&lt;List&lt;Node&gt;&gt; l | void |
| addSelectionListener / removeSelectionListener | 注册 / 注销选中路径变化监听（A5 弱引用多播，注册序触发；路径实际变化才回调，同值守卫同旧口径；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用；多选模式下路径回调静默） | Consumer&lt;String&gt; l | void |
| setSelectionListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addSelectionListener / removeSelectionListener | Consumer&lt;String&gt; l | void |
| getFormValue | 表单值 = getSelectedPath（多选 = 各选中路径逗号连接——label 含逗号无法无损拆回，见「多选与节点可选性」） | — | String |
| setFormValue | 表单回填（null 按清空）：单选转发 setSelectedPath；多选下为**替换**语义（以可解析段为准重建选中集，全段不匹配→清空）——并入选中用 setSelectedPath（多选下为并入），整体替换用 setSelectedNodes（替换语义） | String v | void |
| setInvalid | 校验失败红框 | boolean inv | void |
| setSize | 尺寸档位（触发框高 40/32/28） | int tier | void |

## Node 节点模型

| 字段/方法 | 说明 | 类型 |
|------|------|------|
| label | 节点显示文本（构造必填，null 抛 IAE） | String |
| children | 子节点列表（可后续 addChild 追加） | List&lt;Node&gt; |
| data | 自由业务载荷（组件不解释） | Object |
| disabled | 禁用标志（W12-T4）：setDisabled(true) 禁用节点不可选（弹层点击与程序写入口单点收口拒绝）；既有选中不因禁用变更回退；弹层树里该行静音显示（无 hover 高亮、点击无动作），运行时切换即时刷新 | setDisabled(boolean) / isDisabled() |
| addChild | 追加子节点（null 抛 IAE） | void |
| hasChildren | 是否有子节点 | boolean |
