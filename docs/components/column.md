# Column 垂直排列

组件纵向堆叠的规范容器：子项水平一律靠左、宽度 = 各自 preferred（杜绝 BoxLayout
X-stretching 陷阱），间距走主题 token。

## 基本用法

```java
import javax.swing.JLabel;
import javax.swing.JTextField;
import org.swelement.ui.AstColumn;

AstColumn col = new AstColumn();    // gap=MD(16)（element 档）
col.add(new JLabel("基础信息"));
col.add(new JTextField(20));
col.add(new JTextField(20), AstColumn.FILL_WIDTH);   // 宽度吃满列宽
```

## 排布语义

- preferred 宽 = 最宽子项 preferred 宽，高 = Σ子项高 + gap×(n−1)；minimum = preferred
  （永不压缩）；
- 父容器强拉 Column 宽时子项仍靠左不变形；仅 FILL_WIDTH 子项宽度跟随列宽；
- FILL_WIDTH 口径：宽度无条件等于容器内容宽（容器小于其 preferred 时也**压缩**跟随）——
  列是块级语义；与 [Row](row.md) 的 FILL「容器过小时不压缩、溢出保内容完整」的
  inline 口径相反（两容器各自 javadoc 明示差异）；
- 容器 insets（setBorder 的 EmptyBorder）计入 preferred 并参与布局，FILL_WIDTH 扣除
  左右 insets——可直接用边框承担组间距；
- 隐形子项不占位。

## 间距档位

```java
import javax.swing.JLabel;
import org.swelement.core.theme.Space;
import org.swelement.ui.AstColumn;

AstColumn tight = new AstColumn(Space.SM);   // gap=8（XS/SM/MD/LG/XL/XXL = 4/8/16/24/32/48）
tight.add(new JLabel("块甲"));
tight.add(new JLabel("块乙"));
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstColumn()` / `AstColumn(gap)` | 构造（默认 MD） |
| `add(c)` | 自然宽度加入 |
| `add(c, AstColumn.FILL_WIDTH)` | 加入并声明宽度吃满列宽（再 add(c) 清除标记） |

自检：`java -ea -cp out org.swelement.ui.AstColumn`
