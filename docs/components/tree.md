# Tree 树形控件

层级数据导航控件：`AstTree` 继承 `AstInteractiveComponent`，`TreeNode` 模型
（children + expanded + selected + userObject），可见节点按 DFS 序扁平化渲染（每行
带层级缩进与展开箭头 ▶/▼）。支持折叠/展开过渡动画、单选、可选**三态复选模式**
（勾父全选子、子全勾父自动勾、部分子勾 = 父半选，WebLaF TreeCheckingModel 语义）、
层级虚线连接线开关与三档尺寸。

## 快速开始

```java
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import org.swelement.ui.AstTree;

AstTree.TreeNode root = new AstTree.TreeNode("系统管理");
AstTree.TreeNode users = new AstTree.TreeNode("用户管理");
users.addChild(new AstTree.TreeNode("管理员"));
users.addChild(new AstTree.TreeNode("操作工"));
root.addChild(users);
root.addChild(new AstTree.TreeNode("角色管理"));
root.setExpanded(true);                        // 有子节点的根会自动展开（可显式控制）

AstTree tree = new AstTree(root);
tree.setNodeClickListener(node -> System.out.println("点击: " + node.label));

JFrame frame = new JFrame("导航树");
frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
frame.getContentPane().add(new JScrollPane(tree));
frame.setSize(320, 420);
frame.setVisible(true);
```

## 节点模型（TreeNode）

| 成员 | 说明 |
|---|---|
| `TreeNode(String label)` | 构造（label null 抛 IAE）；公开字段 `label`（显示文本）、`userObject`（自由业务数据） |
| `addChild(TreeNode)` | 添加子节点（null 抛 IAE） |
| `getChildren()` / `hasChildren()` | 子节点列表 / 是否有子节点（直改列表不会刷新视图，重建走 `setRoot`） |
| `setExpanded(boolean)` / `isExpanded()` | 展开/折叠状态 |
| `setSelected(boolean)` / `isSelected()` | 选中状态（组件侧 `selectNode` 维护互斥） |

根节点有子节点时**默认自动展开**；`setRoot(TreeNode)` 可整体替换模型（null 抛 IAE，
重建可见视图）；`getRoot()` 取回。

## 展开与折叠

```java
import org.swelement.ui.AstTree;

AstTree.TreeNode root = new AstTree.TreeNode("r");
AstTree.TreeNode a = new AstTree.TreeNode("A");
a.addChild(new AstTree.TreeNode("A1"));
root.addChild(a);
AstTree tree = new AstTree(root);

tree.expandAll();                    // 递归展开全部
tree.collapseAll();                  // 递归折叠（根节点保持展开）
tree.expandNode(a);                  // 展开指定节点（null 抛 IAE；叶子 no-op）
tree.collapseNode(a);                // 折叠指定节点
tree.toggleNode(a);                  // 切换（叶子 no-op）
```

折叠/展开带 200ms 高度过渡动画；点击行首箭头区域（每级缩进 20px）切换并回调
`setNodeToggleListener(Consumer<TreeNode>)`。

## 选择

```java
import org.swelement.ui.AstTree;

AstTree.TreeNode root = new AstTree.TreeNode("r");
AstTree.TreeNode a = new AstTree.TreeNode("A");
root.addChild(a);
AstTree tree = new AstTree(root);

tree.selectNode(a);                          // 单选：同时清其他节点选中（null 抛 IAE）
AstTree.TreeNode sel = tree.getSelectedNode();   // 当前选中节点（无则 null）
tree.setNodeClickListener(node -> { });      // 点击标签区 → 选中 + 回调
```

- **单选语义**：`selectNode` 全树清选后置中目标；`getSelectedNode()` DFS 查找；
- 点击行首箭头 = 展开/折叠（不选中）；点击标签区 = 选中并触发
  `setNodeClickListener`。

## 复选模式（三态传播）

`setCheckable(true)` 开启：每行节点前绘制 16px 三态复选框（未选/半选/已选），勾选
状态**独立于节点数据模型**（外部集合登记，不写 `TreeNode` 字段，开启/关闭零行为
回归）。

- **父子传播**：勾父 → 子树全勾；子全勾 → 父自动勾；部分子勾 → 父半选；
  半选父点击 → 全选子树；已选点击 → 全不选；
- `setNodeChecked(TreeNode, boolean)`——编程式勾选/取消子树（语义与点击一致，
  触发一次监听）；
- `setCheckedRows(int[])`——按**可见行号**批量替换（先清空再勾选指定行及其全部
  后代；null/越界抛 IAE；触发一次监听，参数为首行节点；空数组不触发）；
- `getCheckedRows()`——已勾选的可见行号（升序；**半选父节点不计入**；未开启复选
  恒返回空数组）；
- `addCheckListener(Consumer<TreeNode>)` / `removeCheckListener(...)`——勾选变更
  回调（用户点击与编程式设置都触发，参数为触发节点）。

```java
import org.swelement.ui.AstTree;

AstTree.TreeNode root = new AstTree.TreeNode("全部");
AstTree.TreeNode group = new AstTree.TreeNode("车间 A");
group.addChild(new AstTree.TreeNode("工位 1"));
group.addChild(new AstTree.TreeNode("工位 2"));
root.addChild(group);
AstTree tree = new AstTree(root);
tree.expandAll();

tree.setCheckable(true);                     // 三态复选框 + 父子传播
tree.addCheckListener(node -> System.out.println("勾选变更: " + node.label));
tree.setNodeChecked(group, true);            // 勾选子树（工位 1/2 随之勾选、父级半选向上传播）
int[] checkedRows = tree.getCheckedRows();   // 已勾选的可见行号（半选父不计）
tree.setCheckable(false);                    // 关闭：行为与未开启完全一致
```

## 外观与尺寸

- `setSize(tier)`——三档（`SIZE_LARGE`/`SIZE_DEFAULT`/`SIZE_SMALL`，或
  `setSize(SizeTier)`；越界 IAE），行高 34/26/22 随档位；
- `setShowGuideLines(boolean)`——层级虚线连接线（默认关闭，EP 默认无连接线）；
- 选中行 = 浅色调底 + primary 派生文字 + 2px 左指示条（S-8 选中态语言）；hover
  主色半透明淡染；超宽标签省略号截断；
- `getPreferredSize()`——按可见行数（上限 12 行）× 档位行高；配合 JScrollPane
  滚动查看全树。

## 方法总表

AstTree 公开成员全列（1 构造器 + 24 方法）。

### 构造与模型

| 方法 | 说明 |
|---|---|
| `AstTree(TreeNode root)` | 构造（root null 抛 IAE；有子节点的根自动展开） |
| `getRoot()` / `setRoot(TreeNode)` | 取根 / 整体替换模型（null 抛 IAE，重建视图） |

### 展开与折叠

| 方法 | 说明 |
|---|---|
| `expandAll()` | 递归展开全部节点 |
| `collapseAll()` | 递归折叠（根保持展开） |
| `expandNode(TreeNode)` / `collapseNode(TreeNode)` | 展开指定节点（叶子 no-op）/ 折叠（null 抛 IAE） |
| `toggleNode(TreeNode)` | 切换展开态（null 抛 IAE；叶子 no-op） |

### 选择与监听

| 方法 | 说明 |
|---|---|
| `selectNode(TreeNode)` | 单选（清其他选中；null 抛 IAE） |
| `getSelectedNode()` | 当前选中节点（无则 null） |
| `setNodeClickListener(Consumer<TreeNode>)` | 节点点击回调（null 抛 IAE） |
| `setNodeToggleListener(Consumer<TreeNode>)` | 展开/折叠回调（点箭头触发；null 抛 IAE） |

### 复选模式

| 方法 | 说明 |
|---|---|
| `setCheckable(boolean)` / `isCheckable()` | 开关复选模式（关闭时行为与未开启完全一致） |
| `setNodeChecked(TreeNode, boolean)` | 勾选/取消子树（语义与点击一致；null 抛 IAE；触发一次监听） |
| `setCheckedRows(int[])` | 按可见行号批量替换勾选（替换语义；null/越界抛 IAE） |
| `getCheckedRows()` | 已勾选可见行号（升序；半选父不计；未开启恒空） |
| `addCheckListener(Consumer<TreeNode>)` / `removeCheckListener(Consumer<TreeNode>)` | 勾选变更监听（null 抛 IAE / 移除） |

### 外观

| 方法 | 说明 |
|---|---|
| `setSize(int)` / `setSize(SizeTier)` | 尺寸档位（行高 34/26/22；int 越界抛 IAE） |
| `setShowGuideLines(boolean)` / `isShowGuideLines()` | 层级虚线连接线（默认关） |
| `getPreferredSize()` / `getMinimumSize()` | 首选（≤12 可见行）/ 最小尺寸 |

节点模型 `AstTree.TreeNode` 全 API 见上文「节点模型」表。常量：
`SIZE_LARGE = 0 / SIZE_DEFAULT = 1 / SIZE_SMALL = 2`。

## 相关组件

- [Cascader](cascader.md)——层级**选择**（弹层多列，适合省市区/组织路径）；
- [Table](table.md)——表格树形层级（数据行的父子分组，支持排序/导出）；
- [Menu](menu.md)——导航菜单（点击跳转语义）。

## V1 边界

- **单选**：无多选行选中（复选模式的「勾选」是独立维度，不等于行选中）；
- 无节点增删 API：改模型后经 `setRoot` 重建（或重建组件）；无懒加载；
- `getCheckedRows`/`setCheckedRows` 以**可见行号**为坐标——折叠会改变行号，节点级
  编程入口用 `setNodeChecked`；勾选集合按节点身份（TreeNode 未覆写 equals）；
- 无键盘展开/折叠（行首箭头为鼠标命中区）；
- 无节点自定义渲染/图标 API（视觉由主题统一）。

自检：`java -ea -cp out org.swelement.ui.AstTree`
