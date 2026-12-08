# BomExplorerView BOM 浏览器

组合层（`org.swelement.composite` 包）聚合组件：左**树表**
（[AstTable](table.md) 树模式，五列）+ 右**详情**（默认 [AstDescriptions](descriptions.md)
六项，`setDetailRenderer` 可换装），`AstSplit` 可拖分栏默认 55/45——
「展开物料树、点节点、右侧看详情」场景的一行级收敛
（[AstMasterDetailView](masterview.md) 同思路，但树模式 + `BomNode` 域类型，不继承）。

**组合层语义**：类名场景后缀 **View** 属组合层封闭后缀词表（Page / Dialog / Bar /
Board / View）——分栏与表格是基件本职，「BOM 树登记 + 行选择 → 节点详情」的域
语义生长在组合层 `AstBomExplorerView`。依赖方向 composite → ui/core/framework
**单向**，由 `tools/LayerBoundaryCheck.java` 门禁断言（全部五个包的产品代码，
含全限定名内联引用）。

## 快速开始

`BomNode` 链式建树 → `setBom` 树形登记 → 展开与选择：

```java
import org.swelement.composite.AstBomExplorerView;
import org.swelement.ui.AstDescriptions;

AstBomExplorerView view = new AstBomExplorerView();
view.setBom(new AstBomExplorerView.BomNode("XF-300", "变速箱总成", 1, "台")   // 根 = 成品
        .child(new AstBomExplorerView.BomNode("XF-300-A", "上壳体总成", 1, "件")  // 中间层 = 半成品
                .child(new AstBomExplorerView.BomNode("ZC-62", "轴承座", 2, "个")) // 叶 = 原料
                .child(new AstBomExplorerView.BomNode("MF-80", "密封垫", 1, "片")))
        .child(new AstBomExplorerView.BomNode("CL-35", "齿轮轴", 4, "根")));
view.expandAll();                                   // setBom 后默认收起（仅根可见）
view.setDetailRenderer(node -> {                    // 可选：换装自定义详情（配置即生效）
    AstDescriptions d = new AstDescriptions(2);
    d.addItem("物料号", node.getMaterial());        // BomNode 域对象直取
    d.addItem("子件数", String.valueOf(node.children().size()));
    return d;
});
AstBomExplorerView.BomNode sel = view.getSelected();  // 树行选择 → 节点（无选择 null）
```

## 树登记与映射

`setBom` 以 **DFS 先序**登记（[AstTableModel](table.md) 树模式 `addRow(parentRaw,
...)` 父先行——child 的 parent 用登记序索引；登记序 = 先序展平序），并维护
raw 行号 → `BomNode` 映射表——`getSelected()` 按内层表选择（view 行号）→
`rawRowOf` → raw → 节点三级换算。`setBom` 重建登记 + 映射并清空选择（右侧回
占位）；`null` 根 = 清空（表 0 行显空态 [AstEmpty](empty.md) `bom.empty`）。

## API

### 树表侧

| 方法 / 常量 | 说明 |
|------|------|
| `setBom(BomNode root)` | 设置 BOM 根（DFS 先序树形登记）：重建登记与映射，清空选择（右侧回占位），展开状态一并复位（默认全部收起，仅根可见）。`null` = 清空（0 行显空态） |
| `expandAll()` | 展开全部已登记父行（模型展开集操作）。树展开状态变更按 AstTable 既有口径清空选择 → 右侧回占位 |
| `collapseAll()` | 收起全部已展开父行（清选同上 → 右侧回占位） |
| `getSelected()` | 当前选中节点（view 行 → raw → 节点映射）；无选择 / 空 BOM 返回 null |
| `TREE_SPLIT_WEIGHT` | 树表侧默认分栏权重常量（0.55，即 55/45） |

### 详情侧

| 方法 | 说明 |
|------|------|
| `setDetailRenderer(Function<BomNode, JComponent> r)` | 详情渲染器：选中节点 → `r.apply(node)` 返回组件换装右侧。**配置即生效**——已有选中时立即按当前选中渲染；无选中保持占位。渲染失败兜底与 MasterDetailView 同契约（抛 RuntimeException / 返回 null → 日志留痕，AstLog + 保持旧详情不炸）。IAE：null |

### BomNode（链式纯数据类）

| 方法 / 构造 | 说明 |
|------|------|
| `BomNode(material, name, qty, unit)` | 物料号 / 名称 / 用量（该层 BOM 用量）/ 单位；null 字符串防御性归一为空串 |
| `child(BomNode c)` | 链式追加子件（可多次，声明序即登记序）。IAE：null |
| `children()` | 子节点列表（live 引用，调用方可继续遍历） |
| `type(String t)` | 显式覆写类型（链式；null = 按结构推导） |
| `getType()` / `getMaterial()` / `getName()` / `getQty()` / `getUnit()` | getters（getType 未覆写返回 null） |

## 类型推导与选择联动语义

- **类型缺省按结构推导**：叶 = 原料（`bom.type.raw`）、根 = 成品
  （`bom.type.finished`）、中间层 = 半成品（`bom.type.semifinished`）——
  `BomNode.type(String)` 可显式覆写（优先于推导）。树表「类型」列与默认详情
  「类型」项同源。
- **默认详情六项**：物料号 / 名称 / 用量 / 单位 / 类型 / 层级深度
  （AstDescriptions，标题 `bom.detail.title`）。
- **选择联动**：树行**选择变化**（非点击）→ 右侧换装——内层 JTable 的
  `ListSelectionModel` 挂 `ListSelectionListener`（`!getValueIsAdjusting()`
  收口），鼠标点击 / 键盘上下键统一（与 MasterDetailView 同构）。
- **同值重选不重复渲染**：节点身份 + renderer 身份 + 数据版本三元组等值短路
  （换渲染器 / 重灌 `setBom` 强制重渲染）。

## V1 边界

- **只读**：无行编辑 / 增删节点通道（BOM 变更走重灌 `setBom`）；
- **用量不递归**：`qty` 是该层 BOM 用量，不做下层汇总或整树毛需求计算；
- 无「恢复默认渲染器」API——`setDetailRenderer` 后默认六项详情即被覆盖（换回需
  自行以等价 renderer 表达）；
- 树表列结构构造期固定（五列），无列定制；单选模式；
- i18n 前缀 `bom.*`（列名 / 详情标签在构造期解析，V1 已渲染组件不随 locale 切换
  自动刷新）；物料号 / 单位为业务数据不翻译。

自检：`java -ea -cp out org.swelement.composite.AstBomExplorerView`
（Showcase 演示：「聚合组件 → BOM 浏览器」，三层 7 节点 + 展开收起 + 自定义
renderer + 重灌 BOM）

## 选中回调与程序定位（W17-T6）

`setOnSelect(Consumer<BomNode>)`——树选中变化公开回调：点击/键盘、程序 `select`/
`selectByMaterial`、`setBom` 重灌与展开清选统一覆盖（清选收 null；**同节点重选不重发**
水位去重；程序选中定位期的展开清选不产生瞬时 null——select 收口为恰一次目标节点通知）。
`select(BomNode)`——登记序定位 + 逐层展开祖先链 + 选中 + best-effort 滚动（null/池外
未命中静默 no-op——选中与回调均不变）。`selectByMaterial(String)`——按值查找形态（DFS
先序**首个**物料号精确匹配、区分大小写；未命中静默 no-op）。

```java
import org.swelement.composite.AstBomExplorerView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

AstBomExplorerView view = new AstBomExplorerView();
AstBomExplorerView.BomNode root = new AstBomExplorerView.BomNode("XF-300", "变速箱总成", 1, "台")
        .child(new AstBomExplorerView.BomNode("XF-300-A", "上壳体总成", 1, "件"));
view.setBom(root);
final List<AstBomExplorerView.BomNode> hits = new ArrayList<AstBomExplorerView.BomNode>();
view.setOnSelect(new Consumer<AstBomExplorerView.BomNode>() { public void accept(AstBomExplorerView.BomNode n) {
    hits.add(n);   // 程序选中同样触发；清选收 null；同节点重选不重发
} });
view.select(root.children().get(0));   // -> 选中 XF-300-A + 回调恰 1 次（原引用）
view.selectByMaterial("XF-300-A");     // 按物料号定位（DFS 首个精确匹配）
view.selectByMaterial("NOPE");         // 未命中静默 no-op（选中与回调均不变）
```

自检：`java -ea -cp out org.swelement.composite.AstBomExplorerView`
