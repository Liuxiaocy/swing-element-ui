# Row 水平排列

组件水平排布的规范容器：手写 LayoutManager（非 BoxLayout/FlowLayout），子项无需
setAlignmentX/setMaximumSize 防御，间距与对齐全走主题 token。

## 基本用法

```java
import javax.swing.JLabel;
import javax.swing.JTextField;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstRow;

AstRow row = new AstRow();                  // gap=SM(8)（inline 档），垂直居中
row.add(new JLabel("设备编号"));
row.add(new JTextField(10));
row.add(new AstButton("查询"));
row.add(new JTextField(10), AstRow.FILL);   // 显式声明才吃剩余空间（多个 FILL 均分）
```

## 排布语义

- preferred 宽 = Σ子项宽 + gap×(n−1)，高 = 最高子项；minimum = preferred（永不压缩）；
- 无 FILL 时多余空间留尾部不分配；子项高度始终取各自 preferred（不纵向拉伸）；
- FILL 口径：仅容器宽于行 preferred 时吃剩余空间；容器小于 preferred 时 FILL 子项
  **不压缩**、行整体溢出容器——行是 inline 语义，溢出保内容完整优于硬塞；
- 容器 insets（setBorder 的 EmptyBorder）计入 preferred 并参与布局；
- 隐形子项（setVisible(false)）不占位。

## 间距与对齐

```java
import javax.swing.JLabel;
import org.swelement.core.theme.Space;
import org.swelement.ui.AstRow;

AstRow lg = new AstRow(Space.LG);                          // gap=24，垂直居中（缺省）
AstRow top = new AstRow(Space.SM, AstRow.VAlign.TOP);      // gap=8，子项贴顶
lg.add(new JLabel("A"));
top.add(new JLabel("B"));
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstRow()` / `AstRow(gap)` / `AstRow(gap, align)` | 构造（默认 SM + CENTER） |
| `add(c)` | 自然尺寸加入 |
| `add(c, AstRow.FILL)` | 加入并声明吃剩余空间（再 add(c) 清除标记） |
| `VAlign` | TOP / CENTER / BOTTOM（垂直对齐，默认 CENTER） |

对照：块级纵向堆叠见 [Column](column.md)；块级子项宽度无条件跟随容器（容器过小时压缩）
的口径与 Row 的 FILL 相反——两组件 javadoc 均明示差异。

自检：`java -ea -cp out org.swelement.ui.AstRow`
