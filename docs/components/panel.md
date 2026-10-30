# Panel 主题安全面板

裸 Swing 组件接入 Ast* 体系的适配桥：裸 JPanel 不透明、用 L&F 默认背景，暗色主题下是
亮色补丁——包一层 AstPanel 即获得正确主题行为（透明/面板两模式）。

## 基本用法

```java
import java.awt.BorderLayout;
import javax.swing.JTable;
import org.swelement.core.theme.Space;
import org.swelement.ui.AstPanel;

AstPanel group = new AstPanel(new BorderLayout());   // 透明分组模式（默认）：不绘制背景
group.add(new JTable(3, 3), BorderLayout.CENTER);
group.setPadding(Space.MD);                          // 四边 16px 内边距（token 化 EmptyBorder）

AstPanel card = new AstPanel(true);                  // 面板模式：fillBlank 底 + borderBase 边 + 主题圆角
```

## 两模式

| 模式 | 构造 | 行为 |
|---|---|---|
| 透明分组（默认） | `new AstPanel()` / `new AstPanel(layoutManager)` | 零绘制，背景由父级决定；无参档内部为 FlowLayout(CENTER, sm, sm) |
| 面板模式 | `new AstPanel(true)` | 绘制基类 paintContainer：fillBlank 底 + borderBase 边 + 主题圆角 |

## 方法

| 方法 | 说明 |
|---|---|
| `AstPanel()` | 透明分组，FlowLayout 居中（间距 sm/sm） |
| `AstPanel(LayoutManager)` | 透明分组，指定布局 |
| `AstPanel(boolean bordered)` | true = 面板模式 |
| `setPadding(Space)` | 四边统一内边距（token 化，替代手写像素） |

自检：`java -ea -cp out org.swelement.ui.AstPanel`
