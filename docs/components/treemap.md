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
