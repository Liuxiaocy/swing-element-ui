# Input 族 / Select / Tree 方法参考（API）

> 语义级方法参考。例子见各组件页；实现剖析见 deep-dive 对应篇。

## AstInput / AstTextArea（文本输入族）

| 方法 | 语义与边界 |
|---|---|
| `getText()` / `setText(String)` | 值口；setText 触发 Document 事件（**同值也发**——整文替换语义），变更监听随之触发 |
| `addChangeListener(Consumer<String>)` / `removeChangeListener` | 任何文本变化多播新文本。**弱引用持有**：匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用。回调线程跟随 setText 调用线程（EDT 约定同 Swing） |
| `setValidator(Function<String,String>)` | 失焦与 `validateNow()` 执行；非 null 返回 = 错误消息（红框置位 + `getValidationError()` 读回）。**红时改字即时复验消红**——仅管辖校验器自置的红，外部 `setInvalid(true)` 不被代清 |
| `validateNow()` | 程序即时校验；true 通过（或未设校验器） |
| `getValidationError()` | 最近校验错误（null = 通过/未校验） |
| `setInputFilter(Predicate<Character>)`（AstInput，批三） | 键入粒度拦截：false 即 consume。控制键/退格恒放行；**粘贴不经此路**——整段校验归 validator（filter 管键入、validator 管值，互补） |
| `setInvalid(boolean)` | 外部红框（表单联动等）；与校验器红互不越权 |
| `setFormValue(String)` / `getFormValue()` | 表单值契约 |
| AstInput 专属：`setPrepend/Append`、`setPrefixIcon`、`setMaxLength`、`setShowSuggestionsOnFocus`、`setColumns` | 前后置文案 / 前缀图标 / 长度限制 / 建议浮层 / 列宽 |

AstInputNumber：值口是 `setValue(double)` / `getValue()` + `setValueListener(Consumer<Double>)`
（自动 precision 归一并 clamp；**批二盘点笔误更正：变更监听本就有**，无需文本口径）。

## AstSelect（选择器）

| 方法 | 语义与边界 |
|---|---|
| `addOption(Option)` / `setOptions(List<Option>)` | 追加 / 整组替换。**setOptions 保留选中集**（远程模式语义：已选标签不随结果刷新丢失） |
| `removeOption(Object value)`（批二） | 按值删首个匹配。**与 setOptions 语义相反**：显式删除即用户意图——若已选中则同步摘除并广播 |
| `removeAllOptions()`（批二） | 清空选项 **与** 选中集（逐项广播）；幂等 |
| `setOptionDisabled(Object value, boolean)`（批三） | Option.disabled 为 final——同构实例替换（label/group 保留）。禁用**已选中项保留选中态**（禁用 = 不可再选入，非取消已选）；选中集同步换实例。幂等 |
| `findOption(String text)`（批三） | 按 label 精确 equals；未命中 null |
| `setSelectedValue(Object)` / `getSelectedValue()` / `getSelected()` / `getSelectedIndex()` / `clearSelection` | 单值口径清空重设 + 差异广播；多选模式 `getSelected()` 返回实例列表 |
| `addSelectionListener(SelectionListener)` / `removeSelectionListener` | per-value 转移语义（同值重选不触发） |
| `setAllowCreate` / `setMaxTagCount` / `setRemoteOptionsProvider` / `setInvalid` | allowCreate / 多选标签上限 / 远程搜索 / 校验红 |

## AstTree（树）

| 方法 | 语义与边界 |
|---|---|
| `findNode(Predicate<TreeNode>)`（批二） | DFS 先序深搜，**含折叠子树**（懒装载未触发子树不可查）；null 谓词 IAE |
| `findNodeByUserObject(Object)`（批二） | equals 匹配（null 与 null 匹配）；首个命中或 null |
| `getNodeByPath(String... labels)`（批三） | 自根逐层 label equals 下行；路径**不含根**；空路径返回根；断路 null |
| `scrollToNode(TreeNode)`（批二） | 展开祖先链 → `scrollRectToVisible` 行可见。不在树中 / null 静默 no-op |
| `setNodeChecked(TreeNode, boolean)` / `checkAll()` / `uncheckAll()`（批二） | 子树级勾选（父节点三态派生）；checkAll/uncheckAll 是根的子树便捷口 |
| `getCheckedRows()` / `setCheckedRows(int[])` / `addCheckListener` / `removeCheckListener` | 勾选行号口径 + 变更监听 |
| `setNodeColor(TreeNode, Color)` / `getNodeColor`（批三） | 自定义色走 B1 类型点通道：**墨色对实际行底自动派生 AA**（消费色免自保对比度）；优先于 setNodeStyler 类型映射；null 清除 |
| `setNodeStyler(Function<Object, NodeKind>)` / `setNodeLabelFormatter` | userObject → NodeKind 语义色点 / 显示文案替换 |
| `setNodeClickListener` / `setNodeDoubleClickListener` / `setNodeToggleListener` / `addCheckListener` | 交互回调族 |
| `expandNode` / `collapseNode` / `expandAll` / `collapseAll` / `setLazyChildren` / `setChildLoader` | 展开族 + 懒装载（装载回调 EDT 投递、dispose 后迟到回调被 A1 守卫拦截） |
| `getRoot` / `getSelectedNode` / `setRoot` | 结构访问 |

**TreeNode**：`label`（显示）、`userObject`（自由数据，styler/formatter 的键）、
`children`；勾选态在树的 `checkedNodes` 集合（非节点字段）——多树可共享节点而
勾选互不污染。

## 线程口径（三组件统一）

所有 setter / 变更 API 按 Swing 惯例 EDT 调用；批二新增的 change listener 回调
线程跟随值写入线程——消费方在非 EDT 写值时自行 invokeLater 包住 UI 副作用。
