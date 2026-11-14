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
