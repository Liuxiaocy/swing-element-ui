# Grid 定宽列栅格

表单/筛选区专用的结构栅格：定宽列等分（±1px）、行优先填充、跨列 span——块级语义，
填满父容器宽度。

## 基本用法

```java
import javax.swing.JTextField;
import org.swelement.ui.AstGrid;

AstGrid grid = new AstGrid(2);       // 2 列，列距/行距 MD(16)
grid.add(new JTextField(10));        // 行优先顺序填充
grid.add(new JTextField(10));
grid.add(new JTextField(10), 2);     // 跨 2 列（span 越界抛 IAE）
```

## 排布语义

- 列等宽：布局时可用宽度均分给各列（余数归首列，相邻列距恒定）；
- 子项在格内水平拉伸填满格宽（表单控件期望等宽）；行高 = 行内最大 preferred，
  顶部对齐；
- minimum = preferred（永不压缩）；span 超出当前行剩余列自动换行起排；
- 容器 insets 计入 preferred 并参与布局（栅格铺满内容区，不侵入边框）；
- `add(c, span)` 覆盖 Container.add(Component,int) 的 index 语义（本组件无 index 用途）。

## 构造边界

- `AstGrid(columns)`：columns ∈ [1,8]，越界抛 IAE；
- `AstGrid(columns, hGap, vGap)`：全参构造（间距档位，默认均 MD）。

## 运行时列数（W10）

`setColumns` 运行时改列数（栅格重排）：分箱/首选尺寸/排布每次均按列数现算，故实现为
改列数 + revalidate + repaint，**不重挂任何子项**——子项及其顺序、可见性不变
（重复 `add(c, span)` 会令子项从容器消失的既有陷阱零接触）。新列数小于既有子项 span 时，
该子项在布局期按列数钳制为满行宽（不越容器）。列数界 1..8 与构造器同口径，越界抛
IllegalArgumentException（抛出时列数不变）。

```java
import javax.swing.JTextField;
import org.swelement.ui.AstGrid;

AstGrid grid = new AstGrid(2);
grid.add(new JTextField(10));
grid.add(new JTextField(10));
grid.add(new JTextField(10), 2);      // 末项跨 2 列
grid.setColumns(1);                   // 栅格重排：按 1 列现算分箱/首选尺寸（不重挂子项；span 2 钳制为满行宽）
// grid.setColumns(9);                // 抛 IAE（"columns: 9"——界 1..8），列数不变
```

**列数读回（W11）**：`getColumns()` 当前列数（构造 / `setColumns` 后等值读回）：

```java
import org.swelement.ui.AstGrid;

AstGrid g = new AstGrid(3);
int c0 = g.getColumns();    // → 3
g.setColumns(4);
int c1 = g.getColumns();    // → 4
```

对照：非等宽的自然排布见 [Row](row.md)/[Column](column.md)；Grid 适合「N 列等宽表单」
结构位。

自检：`java -ea -cp out org.swelement.ui.AstGrid`
