# Ellipsis 文本省略

超宽自动截断显示省略号 + tooltip 悬停显示全文——全自动，不需要调用方测宽。

```java
import org.swelement.ui.AstEllipsis;
import java.awt.Dimension;

AstEllipsis label = new AstEllipsis("超长设备编号 WO-2609-021-CNC-01（工序 40）");
label.setPreferredSize(new Dimension(160, 32));
new javax.swing.JPanel().add(label);
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstEllipsis(String)` | 构造（null IAE） |
| `setText(String)` / `getText()` | 全文读写（热更新 tooltip） |

自检：`java -ea -cp out org.swelement.ui.AstEllipsis`

## 字体与前景基准（W15-T3）

`setFont(Font)` / `setForeground(Color)` 作度量与绘制基准（覆写口只写用户字段——度量与
绘制两路同源取值）：用户自选后**主题切换保留用户基准**；`null` 清除回落主题 token
（fontBase / textPrimary 对称口径）。用户自选色可读性（WCAG AA）由调用方负责。

```java
import org.swelement.ui.AstEllipsis;
import java.awt.Color;
import java.awt.Font;

AstEllipsis ellipsis = new AstEllipsis("超长工序描述 WO-2609-031-CNC-04（收窄时省略号截断）");
ellipsis.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));   // 大字号作基准（首选高随之增长）
ellipsis.setForeground(new Color(0x9B59B6));                   // 用户前景基准
ellipsis.setForeground(null);                                  // null 清除回落主题 textPrimary
