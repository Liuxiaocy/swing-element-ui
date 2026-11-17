# Treemap 矩形树图

squarify 算法（Bruls/Huizing/van Wijk）矩形树图：当前根经布局铺满绘制区（四周 element 间距
留白），叶子面积 ∝ 值（常规树纵横比 ≤ 2；极端悬殊值不抛异常但不保证比例）；叶色 = 色板按
path[0]（顶层子树序号）着色——下钻后按子树内序重新着色保持色相对比；矩形间 1px 间隙露底色；
标签（名称 + 值）仅在矩形宽高均 ≥ 2×caption 行高时显示，文字色按底色黑/白择优（WCAG AA）。

交互：hover 叶子 → tooltip「路径名链： 值」；点击叶子矩形 → 其顶层子树节点下钻一级；
`drillDown(int...)` 支持任意相对当前根的路径，`drillUp()` 沿栈恢复；下钻/上钻/换根 fade 渐入。

```java
import java.util.Arrays;
import org.swelement.chart.TreemapNode;
import org.swelement.ui.AstTreemap;

TreemapNode tree = TreemapNode.group("销售",
        Arrays.asList(
                TreemapNode.group("华东", Arrays.asList(
                        TreemapNode.leaf("上海", 120), TreemapNode.leaf("杭州", 80))),
                TreemapNode.group("华北", Arrays.asList(
                        TreemapNode.leaf("北京", 95), TreemapNode.leaf("天津", 55)))));
AstTreemap treemap = new AstTreemap(tree);
```

## 数据模型 TreemapNode

- `leaf(name, value)`：value 必须 &gt; 0 且有限——NaN/±∞ 统一拒绝（IAE，消息含
  "must be finite"，**V5 破坏性收紧**：此前 NaN 会静默通过 ≤0 比较漏过）。
- `group(name, children)`：children 非 null 非空且元素非 null；本节点值 = 子节点值之和
  （递归求和，和非有限 → IAE）。
- 不可变值对象：children 防御性拷贝 + 不可修改视图；叶子 `getChildren()` 返回空列表。

## Treemap 方法

| 方法 | 说明 |
|---|---|
| `AstTreemap(TreemapNode root)` | 构造（root null → IAE） |
| `setRoot(TreemapNode)` | 换根：清空下钻栈与 hover/tooltip，fade 渐入（null → IAE） |
| `drillDown(int... path)` | 下钻：相对当前根的 children 下标链（如 `drillDown(0, 2)`）；空路径/负数/越界/中间穿过叶子 → IAE（状态不变） |
| `drillUp()` | 上钻一级（栈恢复）；空栈 no-op |

自检：`java -ea -cp out org.swelement.ui.AstTreemap`（数据模型与布局另见
`java -ea -cp out org.swelement.chart.TreemapNode`、`java -ea -cp out org.swelement.chart.Squarify`）

## 点击事件（W6 批次 B）

`addLeafClickListener(Consumer<String[]>)` / `removeLeafClickListener(...)`：mouseReleased
左键、无拖拽（<4px）单击命中叶子矩形时回调 `accept(路径名链)`——链 = 从**当前根**到被点
叶子的名称序列（与 hover tooltip 路径名链同源，如 `["华东","上海"]`）；**下钻后链变短**
（根变为华东后点上海回调 `["上海"]`）。当前根本身为叶子时为单名链 `[叶子名]`。与既有
press 下钻语义并存：点击叶子会同时下钻并派发（路径链在改根前的 press 期解析快照）。
块间隙与四周留白不派发。A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后
静默失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import java.util.Arrays;
import org.swelement.chart.TreemapNode;
import org.swelement.ui.AstTreemap;

TreemapNode tree = TreemapNode.group("销售", Arrays.asList(
        TreemapNode.group("华东", Arrays.asList(TreemapNode.leaf("上海", 120))),
        TreemapNode.leaf("华南", 60)));
AstTreemap treemap = new AstTreemap(tree);
final java.util.function.Consumer<String[]> onLeaf = new java.util.function.Consumer<String[]>() {
    public void accept(String[] chain) {
        System.out.println("命中叶子路径：" + Arrays.toString(chain));   // 根级点上海 → [销售, 华东, 上海]
    }
};
treemap.addLeafClickListener(onLeaf);   // onLeaf 须保持外部引用（A5 弱引用纪律）
```

## 下钻导航状态与监听（W16）

`addDrillListener(Consumer<TreemapNode>)`——drill 状态变更监听，**三条触发路径全覆盖**：
叶子点击（press 自动下钻）、`drillDown(int...)`、`drillUp()` 成功后回调 `accept(新当前根)`
（与 `getCurrentNode()` 同引用）；非法路径 IAE 失败、空栈 `drillUp` no-op 均不派发；
**`setRoot` 换根重置不派发**（换根是数据面替换而非下钻导航）。A5 弱引用注册——匿名
lambda 无外部引用会被 GC 后静默失效，请以页面字段或 `putClientProperty` 挂事件源保持
引用；注销走 `removeDrillListener`（未注册时无操作）。`getCurrentNode()`——当前显示根（恒非 null）；`getDrillPath()`——当前根相对初始根
的 children 下标链（**与 `drillDown` 入参同构**——`drillDown(getDrillPath())` 可精确还原
层级）；`canDrillUp()`——下钻栈非空。
**逐级入栈语义**：`drillDown` 跳级路径每一级的父节点都进下钻栈——跳级 `drillDown(0, 1)`
后需两次 `drillUp` 回原根（`getDrillPath` 对跳级同样精确可推导）。

```java
import org.swelement.chart.TreemapNode;
import org.swelement.ui.AstTreemap;
import java.util.Arrays;
import java.util.function.Consumer;

TreemapNode tree = TreemapNode.group("全渠道", Arrays.asList(
        TreemapNode.group("华东", Arrays.asList(
                TreemapNode.leaf("上海", 60), TreemapNode.leaf("苏州", 25))),
        TreemapNode.leaf("华南", 30)));
AstTreemap chart = new AstTreemap(tree);
final Consumer<TreemapNode> onDrill = new Consumer<TreemapNode>() {
    public void accept(TreemapNode node) {
        System.out.println("当前根：" + node.getName());   // onDrill 须保持外部引用（A5 弱引用纪律）
    }
};
chart.addDrillListener(onDrill);
chart.getDrillPath();                       // -> []（根态）
chart.drillDown(0, 1);                      // 全渠道 → 华东 → 苏州（逐级入栈）
chart.getCurrentNode().getName();           // -> "苏州"
chart.getDrillPath();                       // -> [0, 1]（与 drillDown 入参同构）
chart.canDrillUp();                         // -> true
chart.drillUp();
chart.getCurrentNode().getName();           // -> "华东"（逐级回溯一级）
chart.getDrillPath();                       // -> [0]
```
