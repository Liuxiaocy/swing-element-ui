# MasterDetailView 主从视图

组合层（`org.swelement.composite` 包）聚合组件：左 master（[AstTable](table.md)
简列表，单选）+ 右 detail（渲染器换装容器），`AstSplit` 可拖分栏——「列表选条目、
右侧看详情」场景的一行级收敛。

**组合层语义**：类名场景后缀 **View** 属组合层封闭后缀词表（Page / Dialog /
Bar / Board / View）——布局分栏是 `AstSplit` 的本职（纯两栏布局继续用它），
「选择 → 详情联动」的换装语义生长在组合层 `AstMasterDetailView`。依赖方向
composite → ui/core/framework **单向**，由 `tools/LayerBoundaryCheck.java` 门禁断言（全部五个包的产品代码，
含全限定名内联引用）。

## 快速开始

三步接线：列定义 → 行数据 → 详情渲染器（行值 → 任意组件）：

```java
import java.util.ArrayList;
import java.util.List;
import org.swelement.composite.AstMasterDetailView;
import org.swelement.ui.AstDescriptions;
import org.swelement.ui.AstTableColumn;

AstMasterDetailView view = new AstMasterDetailView();
view.setMasterColumns(new AstTableColumn("编码", 110),
        new AstTableColumn("名称", 180), new AstTableColumn("类型", 90));
List<Object[]> rows = new ArrayList<Object[]>();
rows.add(new Object[]{"M-001", "轴承座", "标准件"});
rows.add(new Object[]{"M-002", "密封圈", "辅料"});
rows.add(new Object[]{"M-003", "端铣刀 D20", "备件"});
view.setMasterData(rows);
view.setDetailRenderer((rawRow, values) -> {        // 行值快照 → 详情组件
    AstDescriptions d = new AstDescriptions(2);
    d.setTitle("物料（" + values[0] + "）");
    d.addItem("编码", String.valueOf(values[0]));
    d.addItem("名称", String.valueOf(values[1]));
    d.addItem("类型", String.valueOf(values[2]));
    d.addItem("备注", "库存充足", 2);                // 跨两列
    return d;
});
```

构造即装配：左 master（占位单列 AstTable，SINGLE 单选）+ 右 detail（默认占位
`AstEmpty(masterview.placeholder)`「选择左侧条目查看详情」）装入 `AstSplit`
（默认 40/60 分栏权重 `MASTER_SPLIT_WEIGHT = 0.4`，可拖重分栏）。初始 / 无选择
时右侧恒显占位；`setDetailPlaceholder(JComponent)` 可换装自定义占位
（无选择时设置立即生效）。

## API

| 方法 / 常量 | 说明 |
|------|------|
| `setMasterColumns(AstTableColumn... cols)` | **重建** master 表（AstTable 列构造期固定，与 `AstCrudPage.setColumns` 同构）——单选与选择接线自动迁移；列结构已变，旧数据 / 旧选择不迁移（右侧回占位），随后需重新 `setMasterData`。IAE：null / 空数组 |
| `setMasterData(List<Object[]> rows)` | 行数据（V1 内存全量）：行数组**防御性逐行拷贝**后灌表（调用方后续改原数组不影响视图与 renderer 收值）；`AstTable.setRows` 清空选择（既有口径）→ 右侧回占位。IAE：null / 任一行为 null / 行宽 ≠ 当前列数 |
| `setDetailRenderer(BiFunction<Integer, Object[], JComponent> r)` | 详情渲染器：选中行 i → `r.apply(i, rows.get(i))` 返回组件换装右侧。**配置即生效**——已有选中时立即按当前选中渲染。IAE：null |
| `setDetailPlaceholder(JComponent c)` | 无选择占位（默认 `AstEmpty(masterview.placeholder)`）。当前正显占位时立即换装；显示详情时下次回占位生效。IAE：null |
| `getSelectedRawRow()` | 当前选中行（**数据视图行号**口径，与 renderer 收到的 rawRow 同一空间）；无选择 -1 |
| `setSelectedRawRow(int rawRow)` | 程序选中（联动详情渲染）；`-1` 清选回占位。best-effort 滚动 master 表使该行可见。越界抛 IndexOutOfBoundsException（AstTable 门面口径） |
| `MASTER_SPLIT_WEIGHT` | master 侧默认分栏权重常量（0.4，即 40/60） |
| `getPagination()` | 底部分页器（W11 读回；构造即有） | |
| `getSelectedRowValues()` | 当前选中行值（W11：防御性副本；无选择 null） | |

## 选择联动语义（三路统一）

master 行**选择变化**（而非「点击」）驱动右侧换装。读源裁定（javadoc 口径）：

- AstTable 门面唯一行监听 `setRowClickListener` 为**单击**语义（单槽、键盘
  导航不触发），不适用；
- `AstTableModel.SelectionListener` 为模型侧写入口回调——UI 选择经镜像写入时
  clear-then-set **双触发**且等值跳过，时序不精确；
- 故经内层 JTable 的 `ListSelectionModel` 挂 `ListSelectionListener`
  （`!getValueIsAdjusting()` 收口；内层表经 BFS 定位，与 `AstCrudPage` 内层表
  接线先例同构）——**鼠标点击 / 键盘上下键 / 程序 `setSelectedRawRow` 三路统一**
  覆盖。

**同值重选（选择未变化）不重复渲染**：renderer 身份 + 数据版本 + 行号三元组
等值短路。`setDetailRenderer` 配置即生效即依赖 renderer 身份入短路键（换渲染器
强制重渲染）。

## 渲染契约与异常兜底

选中行 r → `renderer.apply(r, rows.get(r))`（rawRow = 数据视图行号、values =
该行原始值数组快照）：

| 路径 | 行为 |
|------|------|
| renderer 抛 RuntimeException | **System.err 记录 + 保持旧详情不炸**（未渲染过则保持占位）；选择联动不受影响 |
| renderer 返回 null | 同上：记录 + 保持旧详情 |
| 无 renderer 配置 | 选中不换装（保持占位） |
| 无选择 / 初始 / `setMasterData` 清选 | 右侧显示占位（默认或自定义） |
| setDetailRenderer 时已有选中 | **立即按当前选中渲染**（配置即生效） |

master 侧程序选择两入口（`setSelectedRawRow` / `setMasterData`）在事件路之外
各做一次确定性收口（`refreshDetailFromSelection` 幂等）——无事件路径
（同值 / 无变化）下行为一致。

## V1 边界

- **master 数据：V1 为内存全量；V2-3 起增 loader 双模式（见下文 W17-T1 节），仍无
  分页通道**（留档）：`setMasterData` 一次性灌入（内存模式），loader 模式分页取数
  （批三评估——CrudPage 的 DataLoader 双模式为主从视图的既定先例）；
- 行宽须匹配当前列数（先 `setMasterColumns` 再 `setMasterData`；占位表单列）；
- `setMasterColumns` 重建后既有行数据与选择不迁移（列结构已变），需重新灌数据；
- master 表单选（SINGLE）——多选主从（聚合详情）V1 不做；
- `AstSplit` 子组件构造期固定：分栏两侧结构（master holder / detail pane）不
  可替换，业务定制经 `setDetailRenderer` / `setDetailPlaceholder` 表达。

自检：`java -ea -cp out org.swelement.composite.AstMasterDetailView`
（Showcase 演示：「聚合组件 → 主从视图」，物料 12 行 + 描述列表联动 + 清除选择）

## 选中回调与行增量（W17-T1）

`setOnSelectionChanged(Consumer<Object[]> cb)`——master 选中行变化公开回调：用户点击/键盘、
程序 `setSelectedRawRow`、数据重灌/增删行清选三路统一覆盖；**同值重选不重发**（水位去重），
负载为选中行值数组**防御性快照**，清选（-1）收 `null`；仅选中行号变化才通知——水位按
行号去重，`refreshDetail()` 强制重渲染与 `updateMasterRow` 行值原位更新均不触发本回调
（**含当前选中行被 `updateMasterRow` 原位更新**——行号未变即不重发，详情重渲染照常、
选择回调不发）；null 清除。

行增量三件（**仅内存模式**——loader 模式抛 IllegalStateException）：`addMasterRow`
（末尾追加，元素非 null 增量口径，追加触发清选）/ `updateMasterRow`（原位更新、选择保留，
选中行详情即时重渲染）/ `removeMasterRow`（越界静默 no-op，删行清选）。`setLoading(boolean)`
统一加载态（主区 TABLE 骨架，loader 取数期自动进出）；`refreshDetail()` 公开化强制刷新通道
（重置同值短路键重走 renderer）。

```java
import org.swelement.composite.AstMasterDetailView;
import org.swelement.ui.AstTableColumn;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

AstMasterDetailView view = new AstMasterDetailView();
view.setMasterColumns(new AstTableColumn("编码", 110), new AstTableColumn("名称", 180));
List<Object[]> rows = new ArrayList<Object[]>();
rows.add(new Object[]{"M-001", "铝锭"});
rows.add(new Object[]{"M-002", "轴承钢"});
view.setMasterData(rows);
final List<Object[]> hits = new ArrayList<Object[]>();
view.setOnSelectionChanged(new Consumer<Object[]>() { public void accept(Object[] v) {
    hits.add(v == null ? null : v.clone());   // 防御性快照；清选收 null
} });
view.setSelectedRawRow(1);   // 程序选中同样触发 -> hits[0]=[M-002, 轴承钢]
view.addMasterRow(new Object[]{"M-003", "密封垫"});   // 追加触发清选 -> 回调收 null
view.updateMasterRow(0, new Object[]{"M-001", "铝合金锭"});   // 原位更新（选择回调不发）
view.removeMasterRow(9);   // 越界静默 no-op
view.setLoading(true);     // 主区骨架（loader 取数期自动进出——同一开关）
view.setLoading(false);
view.refreshDetail();      // 强制重走 renderer（不触发选择回调）
```

自检：`java -ea -cp out org.swelement.composite.AstMasterDetailView`
