# Split 主从分栏

JSplitPane 的主题化包装：1px 分隔线（borderBase 同色同宽）、拖动实时重排、首次定尺寸
时按比例落位——主从视图/编辑器分栏的规范件。

## 基本用法

```java
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTree;
import org.swelement.ui.AstSplit;

AstSplit split = new AstSplit(new JScrollPane(new JTree()), new JLabel("详情面板"));
split.setResizeWeight(0.4);                     // 可选：默认 0.3；越界 [0.0,1.0] 抛 IAE
split.setOrientation(JSplitPane.VERTICAL_SPLIT);   // 可选：上下分栏（默认水平）
```

## 行为语义

- 默认比例 0.3 在首次获得真实尺寸时按当前方向一次性应用（doLayout 钩子），此后交还
  用户拖动；resizeWeight 继续负责窗口缩放时的增量分配；
- 同值 setOrientation 为无操作——不重播比例、不清用户已拖动的分隔线位置；换向时
  立即按新方向重放当前比例；
- 水平方向首（左）组件最小宽 160px（拖动不塌缩）；垂直方向首（上）组件最小尺寸交还
  其自然值，方向切换时重算（不冻结构造期快照）；
- 分隔线颜色取 borderBase，主题切换时刷新；continuousLayout 开、oneTouch 不开
  （保持 1px 极简分隔线）。

## 方法 / 常量

| 方法 / 常量 | 说明 |
|---|---|
| `AstSplit(first, second)` | 构造（水平，比例 0.3；first/second 为 null 抛 IAE） |
| `setResizeWeight(w)` / `getResizeWeight()` | 增量分配权重（0.0=全给 second，1.0=全给 first） |
| `setOrientation(o)` / `getOrientation()` | HORIZONTAL_SPLIT / VERTICAL_SPLIT |
| `getFirstComponent()` / `getSecondComponent()` | 首/末组件读回（W11：构造入参原引用） |
| `DEFAULT_RESIZE_WEIGHT` | 0.3 |
| `MIN_FIRST_SIZE` / `DIVIDER_SIZE` | 首组件最小宽 160 / 分隔线宽 1 |

自检：`java -ea -cp out org.swelement.ui.AstSplit`

## 折叠族与首显比例（W15-T3）

折叠族四口：`setFirstCollapsed(boolean)` / `setSecondCollapsed(boolean)` 槽宽归零（再展开
回折叠前位置）、`isCollapsed()` 读回；最小尺寸 `setFirstMinimumSize(Dimension)` /
`setSecondMinimumSize(Dimension)`（null 恢复默认钳制）。`setInitialRatio(double)` 显式首显
比例——**仅首显生效**（1.5/-0.1 抛 IAE）；既有 `setResizeWeight(w)` 会同步首显比例（既有
耦合，行为不变），但显式 `setInitialRatio` 只改首显、**不动权重**（不对称语义 javadoc 写死）。

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setFirstCollapsed / setSecondCollapsed | 槽折叠（再展开回折叠前位置） | boolean | void |
| isCollapsed | 任一侧折叠即 true | — | boolean |
| setFirstMinimumSize / setSecondMinimumSize | 最小尺寸（null 恢复默认钳制） | Dimension | void |
| setInitialRatio / getInitialRatio | 显式首显比例（仅首显生效；不动 resizeWeight） | double | void / double |

```java
import org.swelement.ui.AstSplit;
import java.awt.Dimension;
import javax.swing.JLabel;

AstSplit split = new AstSplit(new JLabel("主区"), new JLabel("详情"));
split.setInitialRatio(0.6);          // 首显分隔线即 0.6W（仅首显生效）
double ratio = split.getInitialRatio();   // -> 0.6
split.setFirstCollapsed(true);       // 折叠左栏（槽宽归零）
boolean folded = split.isCollapsed();     // -> true
split.setFirstCollapsed(false);      // 展开：回折叠前位置
split.setFirstMinimumSize(new Dimension(200, 50));
