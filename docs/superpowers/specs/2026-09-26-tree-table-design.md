# 树表格设计（V2 备忘池·阶段三降 V2 正式项）

日期：2026-09-26
状态：生效中
来源：阶段三收尾设计降 V2 备忘（CHANGELOG「树表格为 AstTable 大改造：树形展开列 + 表格列族正交组合，牵动模型/渲染/选择三层」）；MES 刚需：BOM/工艺路线/设备树/工单层级。
前置：AstTable 2.0 五件套（Model/Core/Bridge/Column/Table）；C7 详情展开行的 chevron 绘制/命中机制为本设计复用蓝本。

## 1. 目标与范围

AstTable 支持行级树形层级：第一叶子列承载**缩进 + 展开 chevron**，子行是真实数据行
（参与选择/导出/行状态，区别于 C7 详情区块）。

### V1 边界（明确不做）

- **可配置树列**：固定第一叶子列（leaf col 0）承载树形，文档注明。
- **懒加载**：子节点必须随父先行登记（`addRow(parent, ...)`），无异步装载。
- **筛选「祖先命中保留子树」**：V1 筛选为自上而下裁剪（§4）。
- **拖拽改层级 / 多父 / 环检测**（父先行登记天然无环）。
- 树模式下 **C7 详情展开互斥让位**（§5）。

## 2. 模型层（AstTableModel）

### 2.1 登记

```java
/** 树形登记：parentRaw = 父行原始索引（-1=根）；父必须先于子登记（否则 IAE 附值）。
 *  返回新行原始索引。values 语义与既有 addRow 完全一致。 */
public int addRow(int parentRaw, Object... values)
```

- 内部 `int[] parentRaw` 平行数组——raw 行 append-only（无 removeRow，setRows/clearRows 整体替换），
  平行数组安全。
- **树模式激活口径**：存在 parentRaw ≥ 0 的登记即树模式（`isTreeMode()`）；
  纯平表（全部 -1）走既有路径，渲染与行为逐值同旧（零回归红线）。

### 2.2 查询

```java
boolean isTreeMode()
int parentOf(int rawRow)          // -1=根/平表
int depthOf(int rawRow)           // 根=0，沿父链
boolean hasChildren(int rawRow)
boolean isTreeExpanded(int rawRow)
public void toggleTreeExpanded(int rawRow)   // 无子行 no-op
public void setRowExpanded(int rawRow, boolean on)  // IAE：rawRow 越界
public void expandAll() / collapseAll()
```

- `treeExpanded` 为**独立于 C7 `expanded` 的独立集合**——两个语义绝不共享状态。
- 展开/收起变更 → `rebuildView()` → `viewGen++`（结构代数既有纪律）。

### 2.3 视图重建（树分支）

`rebuildView()` 增树分支：`isTreeMode()` 时 base = **自根 DFS**（raw 顺序即登记序）：

1. 只走 `treeExpanded` 已展开父的子层（未展开父的整棵子树不入视图）；
2. **兄弟排序**：既有 sortLeaf/sortDir 比较器只对兄弟集合递归重排（父定子随——
   子行永远跟随父行，全局扁平排序在树模式禁用语义）；
3. **筛选裁剪**：`filter.test(node)` 不过 → 该节点及其子树整体不入视图
   （自上而下裁剪；子匹配父不匹配 ⇒ 子随父隐藏，V1 语义文档注明）；
4. 平表（!isTreeMode）走既有分支，逐值同旧。

## 3. 渲染与命中（AstTableCore + Bridge）

### 3.1 第一叶子列树形绘制

- 缩进 = `depthOf(raw) × TREE_INDENT`（**16px 常量**；层级缩进是结构关系而非间距，
  遵循规范「层级缩进暂以常量承载」先例——AstMenu 同款）；树模式下恒定留出
  `EXPAND_BTN_W` 按钮位（含叶子行，保证同列文本起点一致）。
- chevron：复用 `drawExpandChevron`（收起 ▶ / 展开 ▼），仅 `hasChildren` 行绘制；
  位置 = 缩进后行首（镜像 C7 :2214 绘制口径），墨色 = 列 0 文字色（AA 由既有口径保证）。
- 列 0 文本起点右移 `depth × TREE_INDENT + EXPAND_BTN_W`；**省略号可用宽度同步收缩**
  （内容显示硬规则：文本不得硬裁剪， ellipsis 宽度 = 列宽 − 偏移 − 既有 margin）。

### 3.2 命中与交互

- 树模式下 `hitExpandIndicator` 语义让位树：命中带 = 列 0 `[depth×TREE_INDENT, +EXPAND_BTN_W)`
  且该行 `hasChildren` → `toggleTreeExpanded`（既有 MOUSE_PRESSED 管线 :1738 同位分流）。
- 树模式判定优先于 C7（互斥见 §5），平表路径逐值同旧。
- **键盘可达（设计理念底线）**：lead 行有子时 `→`=展开 / `←`=收起（无子时交还既有左右语义）。
- 选择/悬停/行状态/spans：视图行语义零改动（视图 = 扁平化可见树）。
- **导出**：`toTsv` 按视图扁平行导出（子行随可见性导出），管线零改动。

### 3.3 冻结列组合（脏条教训防复发）

树列 = 第一叶子列 = 招牌用法常配冻结首列。chevron/缩进经列 0 渲染路径绘制，
冻结带重绘（paintFrozenBand 步骤 2.5 惯例）必须同墨覆盖；selfCheck 加冻结+树组合像素断言。

## 4. 与列族/排序/筛选的正交性

- 列组（组列/叶子列）：列维度与行维度正交，树模式不禁用列组；selfCheck 共存断言。
- 排序：树模式兄弟递归（§2.3）；表头排序点击循环 UI 不变。
- 筛选：自上而下裁剪（§2.3-3）。
- 合并单元格 spans/汇总 summaries：按原始行/视图行既有语义零改动（selfCheck 共存不崩）。

## 5. C7 详情展开互斥

树模式（`isTreeMode()`）下 `expandable()` 语义让位：树 chevron 占据列 0 按钮位，
C7 详情展开（expandTextFn/expandRenderer）在树模式下**不渲染不命中**（API 不删除，
文档注明「树模式与详情展开互斥，V1 裁定」）。平表下 C7 行为零变化。

## 6. 自检方案（TDD）

1. **默认零回归（最高优先）**：纯平表（全部 addRow 无父）渲染 BufferedImage 与基线
   逐字节 samePixels；sort/filter/选择既有断言全部不回退。
2. **树形几何**：三层登记 → 默认全收起（子行不在视图）；expand 后子行出现；
   缩进逐级 +TREE_INDENT 像素断言；chevron 仅 hasChildren 行出现。
3. **兄弟排序**：排序后兄弟按比较器序、子随父（构造父序翻转用例）。
4. **筛选裁剪**：父不过滤 → 子树整体隐藏；父过子不过 → 父在子隐。
5. **展开 API**：toggle/setRowExpanded/expandAll/collapseAll 视图行数断言；viewGen 自增；
   IAE（parent 未先行登记 / setRowExpanded 越界附值）。
6. **冻结+树组合**：冻结首列 + 树形 → chevron/缩进在冻结带可见（像素断言，对「渲染遗漏
   即红」构造）。
7. **键盘**：lead 行 →/← 收展（有子行生效，无子行不吞既有语义）。
8. **互斥**：树模式 + expandTextFn → 详情区块不渲染（高度/像素断言）。
9. **导出**：树模式 toTsv 含可见子行、不含收起子树。
10. 收尾 `build.bat` → 0；计划收尾 `run-checks.bat` → FAILED=0。

## 7. 文档

- `docs/components/table.md` 追加「树形层级」节：addRow(parent,...) 片段（可编译）+
  BOM 场景示例 + V1 边界（固定首列/懒加载不做/筛选裁剪语义/C7 互斥）。
- `CHANGELOG.md` 追加一条（V2 备忘池口径，注明降 V2 项销账）。
