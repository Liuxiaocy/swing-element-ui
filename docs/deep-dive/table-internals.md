# 表格内核：AstTable 的四层架构与编辑覆盖层

> 本文剖析表格家族（AstTable 门面 2000+ 行 / AstTableCore 内核 6250 行 /
> AstTableModel 数据模型 1660 行 / AstTableBridgeModel Swing 桥 486 行）。
> AstTable 是全库最复杂的组件——本文回答「为什么它长这样」。

## 1. 四层职责切分

```
AstTable（门面，public API + 自检）
  ↓ 唯一数据源
AstTableModel（数据模型：raw[] 原始序 / view[] 视图序 / 排序·筛选·分页·树扁平化）
  ↓ Swing 契约
AstTableBridgeModel (AbstractTableModel：桥视图行序 = view + 展开详情行交错)
  ↓ 绘制与交互
AstTableCore（内核：CoreTable(JTable 子类) + 渲染/编辑/滚动/冻结/闪示）
```

为什么桥要单独一层：Swing 的 JTable 行号是**线性连续**的，而表格功能里有
「展开详情行」——详情行可视但不占数据行号。桥把「数据视图 + 展开行交错」
的复杂度封装在 `getRowCount`/`getValueAt`/`isExpandedRow(mr)` 三个点后面，
内核其余部分统一面对「桥行号」线性空间。raw ↔ 桥行的映射缓存以
`viewGen`（结构代数）判定失效——**view 或 expanded 每次改写必自增**，
映射读时惰性重建（无通知机制，改写点清单在 model javadoc 逐一点名）。

## 2. 编辑覆盖层：不可变底座上的可变补丁

AstTable 的数据流是单向不可变风格：`setRows` 整表替换 `raw`（防御拷贝），
而单元格编辑**不写模型**——写入 `editOverlay`（HashMap<Long, Object>，
键 = `(long) rawRow << 16 | leafCol`）：

```
实效值 cellValueAt(br, col) = editOverlay[key]  ??  bridge.getValueAt(br, col)
```

这个设计一举解决了四个问题：

1. **撤销/重做**：undo 单元记录 (键, old, new)，undo 时 old==模型原值的格
   直接 `overlay.remove`（回到未编辑态），否则 put 回旧值——撤销栈与覆盖层
   同构，无第二份状态
2. **脏行语义**：`dirtyRawRows` 与覆盖层同生命周期（setRows/批量提交/丢弃
   时清）；`commitDirtyRows` 遍历脏格升序回调 CellEditListener 供消费方
   持久化
3. **粘贴事务**：Ctrl+V 的 TSV 矩阵先逐格 `convertEditorValue` 校验，
   **全部成功才写** overlay（任一失败整批拒绝，无半写状态）
4. **查询一致性**：findRow/findRows 的「实效值」口径与 getValueAt 同一
   函数——编辑后查询自动跟随（批一 selfCheck 钉）

键空间 16 位列宽是刻意的：`(long) raw << 16 | leafCol` 使单元格键可以
与撤销键、墨色/底色覆盖层键**完全同源**（批三墨色族直接复用 cellBgKey）。

## 3. 视图序与全量序：分页切片的正确基准

`AstTableModel.view[]` 是筛选 → 排序 → **分页切片**后的行号数组——这是
渲染序，也是 `rawRowOf(viewIdx)` 的语义。坑在批二：scrollToRow 需要
「目标行在第几页」，而 view 已被切片，**不可反推全量序**。

修复：rebuildView 在切片前留档 `fullView`（筛选+排序后、切片前的序）+
`fullViewIndexOf(raw)`。教训浓缩成一条规则：**当一个数组被多级变换
（筛选→排序→切片）逐级改写时，任何需要「回溯前级」的功能都必须在前级
落点留档**，否则只能整链重放。

## 4. 行底决策链与单行 memo

渲染热路径每格要问「这个格的底色/墨色是什么」。决策链（批一收敛为
`plainRowBase` 单点）：

```
格自定义色（renderer 不透明化）      ← 批一，最高
  ▼ 行绘制层：
自定义行色 > Status 色斑 > 斑马纹 > fillBlank
  ▼ 叠加（较高层）：
选中色 > hover 淡染 > 闪示渐隐（N2-2 行变更提示）
```

性能关键在 memo：`rowBackground(viewRow)` 的键是
`(viewRow, selected, hover)` 三元组，命中直接返回缓存的 bg/ink/effBg
三值；失效走 `invalidateRowColorMemo()`（refresh/applyFilter/setStripe/
setHighlightOnHover 全覆盖）。**批三的墨色族与自定义行色都选择「写时
invalidate」而非「把键扩展进 memo」**——键扩展会让每格比较变宽，写时
失效只在写路径付出代价。

## 5. 竞态案例：12 处直取断言的根除

AstCrudPage selfCheck 在满载下偶发红（AstCrudPage.java 固定墙钟窗
sleep(300/400) 断言），并发 4 实例压测 8/12 红。jstack 定位两层根因：

1. **断言竞态**：`setCurrentPage(2)` 后直取 `getValueAt(0,0)`——分页计数
   先于表格行回填落地，瞬时空表态 `bridgeRowOfDataRow` 抛 IOOBE。
   修复：12 处直取断言改 `awaitCell`/`awaitRowsMin` 轮询门（上限 4s）
2. **JVM 挂起放大器**：断言红时通知弹层未关 → AWT 非守护线程不退 →
   全量跑 120s 超时红。修复：失败路径终局全窗清扫（main catch 块 +
   selfCheck 尾部双兜底）

修后同压 12/12 绿。方法论沉淀：**时序敏感断言一律「轮询条件」而非
「固定 sleep」**——固定窗在负载下必然漏窗，且失败时会留下悬挂的 UI
资源放大故障。

## 6. 树模式与详情行：两种「行」的互斥

树模式（DFS 扁平化 + 缩进 + chevron）与 C7 详情行（行下横跨全宽的展开
面板）是两套「行膨胀」机制，spec §5 裁定互斥：树模式下详情行语义整体
让位（渲染路径直分：`bridge.isExpandedRow(mr)` 的行全列空白 + CoreTable
.paintExpandDetails 全宽绘制）。互斥的理由不是实现难度，而是语义冲突：
树节点的「展开」已被 chevron 占用，同一交互不能再承载详情。

## 7. 冻结列：视觉覆盖层 + 事件命中重定向

Fixed.LEFT/RIGHT 列水平滚动时钉在视口边缘。实现不是拆表，而是：
冻结集合 = 按叶子序的**最大连续前缀/后缀**（与边缘被隔开的冻结列不生效
——最小语义）；绘制走冻结覆盖层带（覆盖滚动内容）；命中测试按覆盖带
平移重定向。T3 的关键修正是横向滚动只重绘可见矩形、冻结带恒重绘
（`visualRect` 视觉口径）。

## 8. 不变式清单

| 不变式 | 锚 |
|---|---|
| 实效值 = 覆盖层优先，与 getValueAt/findRow 同口径 | cellValueAt 单点 |
| view 改写必自增 viewGen；映射读时惰性重建 | model javadoc 改写点清单 |
| 粘贴事务：全部转换成功才写 | P3-T2 路径 |
| undo 恢复到模型原值 = overlay.remove | recordUndo/undo |
| 时序断言 = 轮询条件（禁固定 sleep） | awaitCell/awaitRowsMin |
| 墨色族不自动派生（消费方选墨自保对比度） | 批三 javadoc + AA 断言范围 |
| 树模式与详情行互斥 | spec §5 / 渲染直分 |
| 冻结列 = 连续前缀/后缀最小语义 | 冻结集合构造 |

## 9. 小结

AstTable 的复杂度控制靠三层手段：**键空间复用**（单元格键三处同源）、
**覆盖层模式**（编辑/着色都是不可变底座上的补丁，撤销与查询因此同构）、
**代数失效**（viewGen 让映射缓存无需通知机制）。四层切分的边界在
「谁拥有行号语义」：model 拥有 raw/view，bridge 拥有桥行，core 拥有
Swing 视图行——跨层行号转换只经显式转换函数，没有隐式约定。
