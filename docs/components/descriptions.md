# Descriptions 描述列表

批次/工单详情页高频的高密度键值对展示（P2-D）：N 列**等宽网格**、条目可**跨列**
（span）、**边框/无边框**两形态、标签**三档对齐**（LEFT/CENTER/RIGHT）、可选标题。
确定性口径：列宽按可用宽等分（不做内容测量）、行高 default 档 32
（`getControlHeight(SizeTier.DEFAULT)`）、间距全 Space 语义 token；静态展示，
无编辑交互。超宽文本省略号，截断项悬停显示完整内容（tooltip，内容显示硬规则）。

```java
import org.swelement.ui.AstDescriptions;

AstDescriptions d = new AstDescriptions(3);   // 列数 ≥1（<1 抛 IAE，消息附值）
d.setTitle("批次信息");                        // 可选标题（null = 无标题）
d.addItem("批次号", "L2024-001");             // 单列条目（value 可 null → 空串）
d.addItem("工艺路线", "切片→倒角→研磨", 2);    // 跨 2 列条目（span > 列数钳制为列数）
d.addItem("状态", "OK");
int n = d.getItemCount();                     // → 3
```

## 排布算法（简单换行）

条目按加入序消费列槽：span 先钳制为 min(span, 列数)；当前行剩余槽不足即
**整条换到下一行**（不拆分跨列条目，行尾留白允许），行数由槽位消耗自然得出：

```java
import org.swelement.ui.AstDescriptions;

AstDescriptions d = new AstDescriptions(3);
d.addItem("A", "1");
d.addItem("B", "2");
d.addItem("C", "3");
d.addItem("D", "4");  // 第 0 行槽满 → 整条换行至第 1 行 col0（行尾留白）
```

## 两形态与标签对齐

边框形态（默认）：整体外框 + 单元分隔线（label|value 间、列间、行间）1px
borderBase，label 单元底 fillBase、value 单元底 fillBlank，文本内边距对齐
AstTableCore 的 CELL_PAD_X 口径。无边框形态：无任何线，label textSecondary、
value textPrimary，行间 spaceSm、label 与 value 间 spaceXs（浅色主题下
textSecondary 对底色不达 WCAG AA 时回落 textRegular，AstStatistic 同一策略）。
标签对齐作用于边框形态的 label 单元（value 恒 LEFT；无边框形态 label 内联于
槽首，对齐档不适用）：

```java
import org.swelement.ui.AstDescriptions;

AstDescriptions d = new AstDescriptions(2);
d.addItem("批次号", "L2024-001");
d.addItem("工序", "切片");
d.setBorderVisible(false);                     // 无边框形态（再传 true 切回）
d.setLabelAlign(AstDescriptions.Align.RIGHT);  // LEFT / CENTER / RIGHT（默认 LEFT）
```

## 运行时列数（W10）

`setColumns` 运行时改列数：条目数据不动，排布（简单换行）、列槽等分与首选宽全部按新列数
在下一次布局/绘制时现算——重排复用既有装配路径，无重建。既有条目 span > 新列数时按列数
钳制（addItem 同口径，渲染占满整行）。columns < 1 抛 IllegalArgumentException（消息附值，
同构造器口径；抛出时列数不变）。

```java
import org.swelement.ui.AstDescriptions;

AstDescriptions d = new AstDescriptions(3);
d.addItem("批次号", "L2024-001");
d.addItem("工艺路线", "切片→倒角→研磨", 2);
d.addItem("备注", "紧急插单", 3);       // 跨 3 列
d.setColumns(2);                       // 收窄：条目不动按 2 列重排；既有 span > 2 钳制为满行宽
int cols = d.getColumns();             // → 2
// d.setColumns(0);                    // 抛 IAE（"columns must be >= 1: 0"），列数不变
```

## Descriptions 方法

| 方法 | 说明 |
|---|---|
| `AstDescriptions(int columns)` | 构造：列数 ≥1（<1 抛 IllegalArgumentException，消息附值） |
| `setColumns(int)` / `getColumns()` | 运行时改列数（W10：排布/列槽等分/首选宽按新列数现算，无重建；既有 span 超列数按列数钳制；<1 抛 IAE）/ 当前列数 |
| `setTitle(String)` / `getTitle()` | 可选标题：null = 无标题；标题带 = titleFont 行高 + spaceSm，内容区随之下移 |
| `setBorderVisible(boolean)` / `isBorderVisible()` | 边框/无边框两形态切换，默认边框 |
| `setLabelAlign(Align)` / `getLabelAlign()` | 标签三档对齐（null 抛 IAE）；value 恒 LEFT |
| `addItem(String label, String value)` | 追加单列条目：label 非 null（IAE）；value 可 null（渲染空串） |
| `addItem(String label, String value, int span)` | 追加跨列条目：span ≥1（<1 抛 IAE，消息附值），span > 列数钳制为列数（渲染占满整行） |
| `clearItems()` / `getItemCount()` | 清空全部条目（清空后可重填）/ 当前条目数 |
| `getToolTipText(MouseEvent)` | 截断项悬停返回完整内容（label/value 被省略号截断时；均截断拼接 "label：value"）；未截断返回 null——内容显示硬规则 |
| `getPreferredSize()` | 2×内边距（spaceMd 系）+ 标题带 + 行数×32（无边框形态行间另加 spaceSm） |

## V1 边界

- 动态增删条目的**局部刷新不做**：addItem/clearItems 走 revalidate+repaint 全量
  重绘，数据变更建议整批重设（clear 后重填）；
- value 自定义 renderer 不做（纯文本 + 省略号）；
- 每项独立 loading 不做（Element 语义远端特性，出现需求再议）。

自检：`java -ea -cp out org.swelement.ui.AstDescriptions`
