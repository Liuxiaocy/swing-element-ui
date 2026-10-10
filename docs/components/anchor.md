# Anchor 锚点导航

长滚动页的纵向锚点条（批四十八，AntD Anchor 对齐）：锚点列表（点击滚目标入视）+
滚动联动高亮（视口顶越过哪枚目标，哪枚锚点亮起 primary + 加粗）。参数文档页 /
报表长页的目录侧栏。

```java
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import org.swelement.ui.AstAnchor;

JPanel basicPanel = new JPanel();
JPanel paramPanel = new JPanel();
JPanel longPage = new JPanel(new java.awt.BorderLayout());
longPage.add(basicPanel, BorderLayout.NORTH);
longPage.add(paramPanel, BorderLayout.CENTER);
JScrollPane scrollPane = new JScrollPane(longPage);
AstAnchor anchor = new AstAnchor(
        new AstAnchor.AnchorItem("基本信息", basicPanel),
        new AstAnchor.AnchorItem("参数明细", paramPanel));
anchor.bind(scrollPane);   // 挂视口监听（滚动联动激活；未 bind 时点击跳转 + 手动 setActive）
```

## 机制

- **bind(JScrollPane)**：挂纵向滚动条 AdjustmentListener——滚动即重算激活锚点
  （目标 y ≤ 视口顶 + 24px 的最末满足者）；unbind 幂等解绑；
- **点击**：`scrollRectToVisible`（目标入视，上留 24px 阈值余量）+ 置激活；
- **setActive(JComponent)** 手动（面板外目标 = 清除）；
- 激活锚点 primary 加粗、其余 textRegular 常规；首选尺寸 120 × (锚点数×26+8)。

## Anchor 方法

| 方法 | 说明 |
|---|---|
| `AstAnchor(AnchorItem...)` | 构造（≥1；null/空/含 null 元素 IAE） |
| `bind(JScrollPane)` / `unbind()` | 视口监听挂/解（bind null IAE；幂等） |
| `setActive(JComponent)` / `getActive()` | 手动激活（面板外清除）/ 当前激活目标 |
| `getAnchorCount()` | 锚点数 |

## AnchorItem schema

`new AnchorItem(label, target)`——标签空白 IAE、目标 null IAE。

## V1 边界

- **纵向滚动页**（横向锚点不做）；
- 无滚动 spy 段落进度线；
- 无 hover 悬浮卡。

自检：`java -ea -cp out org.swelement.ui.AstAnchor`
