# Tree 树形控件

> 📖 方法级 API 参考：[input-select-tree](../api/input-select-tree.md)

层级数据导航控件：按深度优先序扁平化渲染 `TreeNode` 模型，每行带层级缩进与展开箭头，支持展开/折叠动画、单选、三态复选与节点样式定制。

## 基本用法

用 `AstTree.TreeNode` 搭建层级模型（有子节点的根默认自动展开），配合 JScrollPane 滚动查看全树；点击标签区域选中并回调点击监听。

```java
import org.swelement.ui.AstTree;

AstTree.TreeNode root = new AstTree.TreeNode("系统管理");
AstTree.TreeNode users = new AstTree.TreeNode("用户管理");
users.addChild(new AstTree.TreeNode("管理员"));
users.addChild(new AstTree.TreeNode("操作工"));
root.addChild(users);
root.addChild(new AstTree.TreeNode("角色管理"));
AstTree tree = new AstTree(root);
tree.selectNode(users);   // 互斥单选（先清空全树选中）
AstTree.TreeNode sel = tree.getSelectedNode();   // 当前选中节点，无则 null
java.util.function.Consumer<AstTree.TreeNode> onClick =
        node -> System.out.println("点击: " + node.label);
tree.addNodeClickListener(onClick);   // 旧单槽 setNodeClickListener 已弃用
```

## 展开与折叠

支持整树递归与单节点控制，切换带高度过渡动画；点击行首箭头区域切换并回调 toggle 监听（不选中节点）。

```java
import org.swelement.ui.AstTree;

AstTree.TreeNode root = new AstTree.TreeNode("根");
AstTree.TreeNode a = new AstTree.TreeNode("分组 A");
a.addChild(new AstTree.TreeNode("子项 A1"));
root.addChild(a);
AstTree tree = new AstTree(root);
tree.expandAll();      // 递归展开全部节点
tree.collapseAll();    // 递归折叠（根节点保持展开）
tree.expandNode(a);    // 展开指定节点（叶子 no-op）
tree.collapseNode(a);  // 折叠指定节点
tree.toggleNode(a);    // 切换展开/折叠状态
java.util.function.Consumer<AstTree.TreeNode> onToggle =
        node -> System.out.println("切换: " + node.label);
tree.addNodeToggleListener(onToggle);   // 点击行首箭头区域触发（不选中节点）
```

## 复选模式（三态传播）

`setCheckable(true)` 开启后每行前置三态复选框，按父子传播语义联动：勾父全选子树、子全勾父自动勾、部分子勾父半选；勾选状态独立于数据模型，关闭后行为与未开启完全一致。

```java
import org.swelement.ui.AstTree;

AstTree.TreeNode root = new AstTree.TreeNode("全部");
AstTree.TreeNode group = new AstTree.TreeNode("车间 A");
group.addChild(new AstTree.TreeNode("工位 1"));
group.addChild(new AstTree.TreeNode("工位 2"));
root.addChild(group);
AstTree tree = new AstTree(root);
tree.expandAll();

tree.setCheckable(true);            // 开启三态复选
tree.setNodeChecked(group, true);   // 编程式勾选子树（语义与点击一致，触发一次监听）
int[] rows = tree.getCheckedRows(); // 已勾选的可见行号（升序，半选父不计入）
tree.addCheckListener(new java.util.function.Consumer<AstTree.TreeNode>() { public void accept(AstTree.TreeNode node) {
    System.out.println("勾选变更: " + node.label);   // sample: skip
} });
```

## 节点样式与文案

节点的 `userObject` 携带业务数据，配合 styler 与 formatter 定制语义色点（`NodeKind`：PRIMARY / SUCCESS / WARNING / DANGER / INFO）与显示文案；未设置或返回 null 时回退默认墨色与 `label`。

```java
import org.swelement.ui.AstTree;

AstTree.TreeNode pump = new AstTree.TreeNode("3 号泵");
pump.userObject = "alarm";
AstTree tree = new AstTree(pump);

tree.setNodeStyler(new java.util.function.Function<Object, AstTree.NodeKind>() { public AstTree.NodeKind apply(Object u) {
    return "alarm".equals(u) ? AstTree.NodeKind.DANGER : null;
} });
tree.setNodeLabelFormatter(new java.util.function.Function<Object, String>() { public String apply(Object u) {
    return "alarm".equals(u) ? "[告警] 3 号泵" : null;
} });
```

## Tree 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| root | 树根节点（构造入参，null 抛 IAE） | TreeNode | — | 必填 |
| size | 尺寸档位，行高 34/26/22 | int / SizeTier | SIZE_LARGE、SIZE_DEFAULT、SIZE_SMALL | SIZE_DEFAULT |
| showGuideLines | 层级虚线连接线开关 | boolean | — | false |
| checkable | 三态复选模式开关 | boolean | — | false |

## Tree 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstTree | 构造树控件（有子节点的根自动展开） | TreeNode root | — |
| setRoot / getRoot | 整体替换模型（重建视图）/ 取根节点 | TreeNode root | void / TreeNode |
| expandAll / collapseAll | 递归展开全部 / 递归折叠（根保持展开） | — | void |
| expandNode / collapseNode / toggleNode | 展开 / 折叠 / 切换指定节点（null 抛 IAE，叶子 no-op） | TreeNode n | void |
| selectNode / getSelectedNode | 互斥单选 / 当前选中节点 | TreeNode n | void / TreeNode（无则 null） |
| addNodeClickListener / removeNodeClickListener | 注册 / 注销节点点击监听（监听器由组件强引用持有，匿名 lambda 可直接传入；注册序触发；add(null) 抛 IAE、remove(null) 无操作） | Consumer l | void |
| addNodeDoubleClickListener / removeNodeDoubleClickListener | 注册 / 注销节点双击监听（监听器由组件强引用持有，匿名 lambda 可直接传入；双击触发一次，单击不触发；同上 null 语义） | Consumer l | void |
| addNodeToggleListener / removeNodeToggleListener | 注册 / 注销节点展开折叠监听（监听器由组件强引用持有，匿名 lambda 可直接传入；点击行首箭头区域触发，不选中节点；同上 null 语义） | Consumer l | void |
| setNodeClickListener / setNodeToggleListener | **已弃用**（单槽遗留口，二次注册覆盖）——改用 addNodeClickListener / addNodeToggleListener 及对应 remove | Consumer l | void |
| setNodeDoubleClickListener | **已弃用**（单槽遗留口；null 清除语义由 removeNodeDoubleClickListener 承接）——改用 addNodeDoubleClickListener / removeNodeDoubleClickListener | Consumer l | void |
| setCheckable / isCheckable | 复选模式开关 | boolean b | void / boolean |
| setNodeChecked | 编程式勾选/取消子树（触发一次监听） | TreeNode n, boolean checked | void |
| setCheckedRows | 按可见行号批量替换勾选（null/越界抛 IAE） | int[] rows | void |
| getCheckedRows | 已勾选可见行号（升序；半选父不计；未开启恒空） | — | int[] |
| addCheckListener / removeCheckListener | 勾选变更监听（点击与编程式都触发） | Consumer l | void |
| setNodeStyler / setNodeLabelFormatter | 语义类型 / 显示文案映射（传 null 清除） | Function kindOf / labelOf | void |
| setSize | 尺寸档位（int 越界抛 IAE） | int tier 或 SizeTier tier | void |
| setShowGuideLines / isShowGuideLines | 层级虚线连接线开关 | boolean b | void / boolean |

节点模型 `AstTree.TreeNode`：公开字段 `label`、`userObject`；构造器 `TreeNode(String label)`（null 抛 IAE）；方法 `addChild`、`getChildren`、`hasChildren`、`isExpanded` / `setExpanded`、`isSelected` / `setSelected`。直接改动子节点列表不会刷新视图，重建走 `setRoot`。


## 高级交互（2026-10-23）

- **方向键盘**（JTree 惯例）：↑/↓ 可见行间移动选中；← 折叠已展开节点/去父节点；→ 展开已折叠节点/去首个子节点。
- **双击**：`addNodeDoubleClickListener(Consumer<TreeNode>)`（监听器由组件强引用持有，匿名 lambda 可直接传入）——双击节点触发一次（单击仍走 nodeClickListener）；旧单槽 `setNodeDoubleClickListener` 已弃用（行为不变）。
- **右键菜单**：`setNodeContextMenuProvider(Function<TreeNode, AstContextMenu>)`——右键节点弹出提供的菜单（返回 null 不弹；未设置则右键透传）。

## 懒装载子节点（W2-4 · 2026-10-26）

千节点组织树 / 多级物料分类不必一次全量构建——节点标记「有子未载」，首次展开
（点击箭头 / 双击 / 键盘 →）按需取子，**增量物化**（不清整树、不丢既有展开与选中态）。

```java
import org.swelement.ui.AstTree;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

AstTree.TreeNode workshop = new AstTree.TreeNode("车间A");
workshop.setLazyChildren(true);                  // 画箭头、首展触发装载
AstTree tree = new AstTree(root);
tree.setChildLoader(new AstTree.ChildLoader() {
    public void loadChildren(AstTree.TreeNode node, Consumer<List<AstTree.TreeNode>> result) {
        result.accept(queryChildLines(node));    // 同步或异步；回调须在 EDT；null/空 = 落叶
    }
});
```

- `setLazyChildren(true)` 后 `hasChildren()` 为 true（展开箭头照画）；
- 装载完成懒标记自动清除、子节点增量 addChild；**空/null 结果落成叶子**（箭头收回）；
- 同节点装载在途防重入；无供给器时懒节点展开回落叶子语义；
- 回调受 `dispose()` 终局守卫（迟到结果不落弃用树）。

## 运行时增量增删（W7 批次 B）

`appendChild(TreeNode parent, TreeNode child)` / `removeNode(TreeNode n)`——模型变更
直接触发扁平行重建与重绘，运行时增删不必再 `setRoot(同根)` 绕路：

- 展开/选中态存于节点自身字段，全树**按节点身份保留**：既有节点展开态下新子即时可见，
  折叠父下追加不增可见行（展开后一并可见）；移除兄弟不触碰其他节点状态；
- `removeNode` 移除节点（含其子树）并清理其运行时登记（展开/选中复位、勾选
  `checkedNodes`、自定义色 `nodeColors`、在途懒装载 `loadingNodes`）——移出的节点重挂
  他处不带旧运行时状态；结构写点与 setRoot 同纪律失效勾选派生态缓存；
- IAE：appendChild 的 parent / child 为 null；removeNode 的节点为 null / 是根节点 /
  不在本树内。

```java
import org.swelement.ui.AstTree;

AstTree.TreeNode root = new AstTree.TreeNode("车间");
AstTree.TreeNode line1 = new AstTree.TreeNode("一期产线");
root.addChild(line1);
AstTree tree = new AstTree(root);
tree.expandAll();
AstTree.TreeNode fresh = new AstTree.TreeNode("CNC-500");
tree.appendChild(line1, fresh);   // 展开父下新子即时可见
tree.removeNode(fresh);           // 移除（含子树）；兄弟展开态按节点身份保留
```

## 搜索过滤（W14-T3）

`filter(String keyword)` / `setFilter(java.util.function.Predicate<String> p)` 搜索过滤：命中节点的**完整路径自动展开呈现**（呈现层展开——不改节点 `expanded` 字段；无命中子树整枝滤除；无命中 → 零可见行）；谓词口同管道（对节点 label 测试）。清除口径：`setFilter(null)` / `filter("")` / `filter(null)` 均全量恢复——恢复按**既有展开态**（过滤期间命中路径的展开是呈现层的，折叠节点本身仍占一行）；过滤激活下 `collapseAll()` 字段照翻但命中路径仍展开呈现。

```java
import org.swelement.ui.AstTree;

AstTree.TreeNode root = new AstTree.TreeNode("系统管理");
AstTree.TreeNode users = new AstTree.TreeNode("用户管理");
users.addChild(new AstTree.TreeNode("管理员"));
users.addChild(new AstTree.TreeNode("访客"));
root.addChild(users);
AstTree tree = new AstTree(root);   // 默认全收起
tree.filter("管理员");               // 命中路径自动展开呈现：系统管理 → 用户管理 → 管理员（3 行可见；访客整枝滤除）
tree.filter("");                    // 清除 → 全量恢复（按既有展开态：收起）
```
