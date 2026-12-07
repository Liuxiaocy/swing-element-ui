# Input 族 / Select / Tree 方法参考（API）

> 语义级方法参考。例子见各组件页；实现剖析见 deep-dive 对应篇。

## AstInput / AstTextArea（文本输入族）

| 方法 | 语义与边界 |
|---|---|
| `getText()` / `setText(String)` | 值口；setText 触发 Document 事件（**同值也发**——整文替换语义），变更监听随之触发 |
| `addChangeListener(Consumer<String>)` / `removeChangeListener` | 任何文本变化多播新文本。**监听器由组件强引用持有**：匿名 lambda 可直接传入。回调线程跟随 setText 调用线程（EDT 约定同 Swing）。**AstFloatField 自 A1 起同款**（同一 TextFieldSupport，按 Document 事件逐次回调） |
| `addActionListener(ActionListener)` / `removeActionListener`（AstInput / AstFloatField，A1） | 回车提交：内层 field 的 Enter 绑定（notify-field-accept）在有人听时启用、经字段原生出口（`postActionEvent`）多播，**事件源重定向为外层组件**。**有人听才吞**（Swing JTextField 原语义）：无人听（无存活外层监听，亦无直挂内层字段的监听）时 Enter 不被内层消费，照常落到外层/窗口级 Enter 绑定（如对话框 Enter=确认）与 JRootPane 默认按钮；注册后 Enter 由本通道消费。AstInput 建议浮层有高亮项时 Enter = 选建议、不触发；密码框同样触发；actionCommand = 当前文本（JTextField 默认口径，密码框亦为明文——勿落日志）。监听器由组件强引用持有（匿名 lambda 可直接传入），add(null) 抛 IAE；EDT 回调。AstScanField 覆写为**恒抛 UnsupportedOperationException**（注册即截停扫码提交——扫码走 `addScanListener`）；AstTextArea / AstInputNumber 不提供（Enter = 换行 / 已有 `addValueListener`） |
| 焦点五件套 `requestFocusInWindow()` / `requestFocus()` / `requestFocus(boolean)` / `isFocusOwner()` / `hasFocus()`（七组件，A1） | 转发内层文本组件（Input / TextArea / InputNumber / FloatField / ScanField 直连内层；SearchInput / AutoComplete 委托内嵌 AstInput 两级级联）；返回值同 Swing 原签名（`requestFocus()` void，其余 boolean）。外层 `setFocusable(false)` 退出 Tab 停靠（`isFocusable()` 不覆写，如实返回 false）；点击装饰区即进入输入；挂外层的 `addFocusListener` 语义不变（不转发焦点监听） |
| `setValidator(Function<String,String>)` | 失焦与 `validateNow()` 执行；非 null 返回 = 错误消息（红框置位 + `getValidationError()` 读回）。**红时改字即时复验消红**——仅管辖校验器自置的红，外部 `setInvalid(true)` 不被代清 |
| `validateNow()` | 程序即时校验；true 通过（或未设校验器） |
| `getValidationError()` | 最近校验错误（null = 通过/未校验） |
| `setInputFilter(Predicate<Character>)`（AstInput，批三） | 键入粒度拦截：false 即 consume。控制键/退格恒放行；**粘贴不经此路**——整段校验归 validator（filter 管键入、validator 管值，互补） |
| `setInvalid(boolean)` | 外部红框（表单联动等）；与校验器红互不越权 |
| `setFormValue(String)` / `getFormValue()` | 表单值契约 |
| AstInput 专属：`setPrepend/Append`、`setPrefixIcon`、`setMaxLength`、`setShowSuggestionsOnFocus`、`setColumns` | 前后置文案 / 前缀图标 / 长度限制 / 建议浮层 / 列宽 |

AstInputNumber：值口是 `setValue(double)` / `getValue()` + `addValueListener(Consumer<Double>)` /
`removeValueListener`（A5 多播——监听器由组件强引用持有，匿名 lambda 可直接传入；自动 precision 归一并 clamp；旧单槽
`setValueListener` 已弃用，保行为。**批二盘点笔误更正：变更监听本就有**，无需文本口径）。

**焦点与回车（A1）**：编程聚焦一律直调组件（`input.requestFocusInWindow()`），库内消费端已同步
清理——AstFormDialog / AstFormDrawer 的「聚焦首个错误字段」改直调，AstFilterBar 的文本接线改走
`addChangeListener` / `addActionListener` 公开通道（不再遍历摸内层文本框）。常驻组件经公开通道
动态接线示例（监听器由组件强引用持有，匿名 lambda 可以直接传入）：

```java
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.swelement.ui.AstInput;

// AstFilterBar 同款：两通道公开口动态接线（监听器由组件强引用持有，匿名 lambda 可直接传入）
// （lambda 体示意——实际为宿主的参数刷新/查询方法，如 onParamsChanged()/onQuery()）
final List<Object> wired = new ArrayList<Object>();   // 实际为组件字段，生命周期 = 组件
AstInput input = new AstInput("搜索");
Consumer<String> onChange = t -> System.out.println("params");
ActionListener onSubmit = e -> System.out.println("query");
wired.add(onChange);
wired.add(onSubmit);
input.addChangeListener(onChange);
input.addActionListener(onSubmit);
```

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
| `addNodeClickListener` / `removeNodeClickListener`、`addNodeDoubleClickListener` / `removeNodeDoubleClickListener`、`addNodeToggleListener` / `removeNodeToggleListener`（A5 多播） | 交互回调族（节点点击 / 双击 / 展开折叠箭头；监听器由组件强引用持有，匿名 lambda 可直接传入；add(null) 抛 IAE、remove(null) 无操作）。旧单槽 `setNodeClick/DoubleClick/ToggleListener` 已弃用（保行为，null 语义逐字保留） |
| `addCheckListener` / `removeCheckListener` | 勾选变更监听（点击与编程式都触发） |
| `expandNode` / `collapseNode` / `expandAll` / `collapseAll` / `setLazyChildren` / `setChildLoader` | 展开族 + 懒装载（装载回调 EDT 投递、dispose 后迟到回调被 A1 守卫拦截） |
| `getRoot` / `getSelectedNode` / `setRoot` | 结构访问 |

**TreeNode**：`label`（显示）、`userObject`（自由数据，styler/formatter 的键）、
`children`；勾选态在树的 `checkedNodes` 集合（非节点字段）——多树可共享节点而
勾选互不污染。

## 线程口径（三组件统一）

所有 setter / 变更 API 按 Swing 惯例 EDT 调用；批二新增的 change listener 回调
线程跟随值写入线程——消费方在非 EDT 写值时自行 invokeLater 包住 UI 副作用。
A1 的回车提交 ActionListener 走 Swing 原生 Enter 通道，恒在 EDT 回调。
