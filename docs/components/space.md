# Space 占位

token 化的 strut/glue 替代品：占位组件的零维保证它不参与交叉轴的 preferredSize 计算
（正方形占位会撑高所在 Row / 撑宽所在 Column，属设计错误，已排除）。

## 基本用法

```java
import javax.swing.JLabel;
import org.swelement.core.theme.Space;
import org.swelement.ui.AstRow;
import org.swelement.ui.AstSpace;

AstRow row = new AstRow();
row.add(new JLabel("左"));
row.add(AstSpace.hglue());        // 水平弹性（0..MAX）：把后续内容推到右缘
row.add(new JLabel("右"));
row.add(AstSpace.h(Space.MD));    // 水平 16px 固定占位（宽=token，高 0）
```

## 四工厂

| 工厂 | 尺寸语义 | 用途 |
|---|---|---|
| `AstSpace.h(Space)` | 宽 = token 值，高 0 | 水平固定占位（不撑高所在 Row） |
| `AstSpace.v(Space)` | 高 = token 值，宽 0 | 垂直固定占位（不撑宽所在 Column） |
| `AstSpace.hglue()` | 宽 0..MAX_VALUE，高 0 | 水平弹性（推挤两侧内容） |
| `AstSpace.vglue()` | 高 0..MAX_VALUE，宽 0 | 垂直弹性（把后续内容推到底） |

Space 六档：XS/SM/MD/LG/XL/XXL = 4/8/16/24/32/48（间距不随主题变化）。

自检：`java -ea -cp out org.swelement.ui.AstSpace`
