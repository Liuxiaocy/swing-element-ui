# Affix 吸顶条

长滚动页顶部固定的操作/标题条（批五十一，AntD Affix 对齐）：包装任意内容（标题 +
按钮组等），配合 `JScrollPane.setColumnHeaderView(affix)` 获得**原生吸顶**（Swing 列头
机制——零侵入不劫持滚动内容）；滚动离开顶部时底缘出现投影线（滚动态视觉暗示），
回顶消失。

```java
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import org.swelement.ui.AstAffix;

JPanel bar = new JPanel(new java.awt.BorderLayout(8, 0));
bar.add(new javax.swing.JLabel("工单 WO-2601-001"), java.awt.BorderLayout.CENTER);
bar.add(new javax.swing.JLabel("状态 · 已过检"), java.awt.BorderLayout.EAST);
JPanel longPageContent = new JPanel();   // 宿主页面的长滚动内容（业务自备）
JScrollPane scrollPane = new JScrollPane(longPageContent);
AstAffix affix = new AstAffix(bar);
affix.bind(scrollPane);
scrollPane.setColumnHeaderView(affix);   // Swing 列头机制 = 原生吸顶
```


## 机制

- **吸顶定位**由列头机制承担（本件只负责外观与滚动态——「定位归宿主、本件管联动」，
  与 [Anchor](anchor.md) 同口径）；
- **`bind(JScrollPane)`**：挂纵向滚动监听——滚动值 > 0 → 投影态（hairline 上叠
  2px 半透明影线）重绘，回顶消；`unbind` 幂等；未 bind 为静态条；
- 首选尺寸 = 内容 + 左右 12px / 上下 4+4px 内距；底板 fillBlank。

## Affix 方法

| 方法 | 说明 |
|---|---|
| `AstAffix(JComponent)` | 构造（null 内容 IAE） |
| `bind(JScrollPane)` / `unbind()` | 滚动监听挂/解（null IAE；幂等） |
| `getContent()` | 被包装内容 |

## V1 边界

- **吸顶**（列头机制）；**吸底不做**（Swing 无对应原生机制）；
- 无占位动画。

自检：`java -ea -cp out org.swelement.ui.AstAffix`
