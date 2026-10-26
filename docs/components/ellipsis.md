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
