# Card 卡片

带标题栏、边框与阴影的信息卡片容器，用于信息展示和内容组织。

## 基本用法

传入标题创建卡片，`setContent` 放入单个内容组件。

```java
import org.swelement.ui.AstCard;
import javax.swing.JLabel;

AstCard card = new AstCard("用户信息");
card.setContent(new JLabel("用户名：张三"));
```

## 阴影三态

三种阴影模式可明确区分：ALWAYS 恒定浅阴影、HOVER 悬停时深阴影、NEVER 无阴影（默认）。

```java
import org.swelement.ui.AstCard;

AstCard always = new AstCard("置顶", true, AstCard.Shadow.ALWAYS);
AstCard hover = new AstCard("详情", true, AstCard.Shadow.HOVER);
AstCard never = new AstCard("列表项", true, AstCard.Shadow.NEVER);
AstCard legacy = new AstCard("旧接口", true, true);   // 兼容构造器：true 映射 HOVER、false 映射 NEVER

always.setShadow(AstCard.Shadow.NEVER);   // 运行时切换（null 抛 IllegalArgumentException）
AstCard.Shadow mode = hover.getShadow();
```

带阴影态卡片本体四周内缩 10px 留出环带画多层软投影，首选尺寸随之同步；NEVER 本体占满整个 bounds。

## 多内容与间距

多参 `setContent` 把多个组件纵向堆叠，相邻间距由卡片统一管理，无需手工写 `Box.createVerticalStrut`。

```java
import org.swelement.ui.AstCard;
import javax.swing.JLabel;

AstCard card = new AstCard("详情");
card.setContent(new JLabel("基本信息"), new JLabel("扩展信息"), new JLabel("操作记录"));
card.setContentGap(20);            // 相邻组件间距（负数抛 IAE，默认 16）
int gap = card.getContentGap();
```

需要完全自定义布局时仍用单参 `setContent(JComponent)`，内容由调用方接管。

## 无头卡片与操作按钮

标题为空字符串时不绘制标题栏（无头卡片，内容区顶置）；标题栏右侧可添加操作按钮。

```java
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCard;
import javax.swing.JPanel;

AstCard headless = new AstCard("", false, AstCard.Shadow.NEVER);   // 无边框无头卡片
headless.setContent(new JPanel());

AstCard card = new AstCard("用户信息");
card.setContent(new JPanel());
card.addHeaderAction(new AstButton("编辑", AstButton.DEFAULT, false));
card.addHeaderAction(new AstButton("删除", AstButton.DANGER, false));
```

标题过长自动省略号截断，且不绘制在右对齐的操作按钮之上。

## Card 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| title | 卡片标题（空串渲染为无头卡片） | String | — | 必填 |
| bordered | 是否显示边框 | boolean | — | true |
| shadow | 阴影模式 | Shadow | ALWAYS、HOVER、NEVER | NEVER |
| contentGap | 多内容相邻间距（px） | int | ≥ 0 | 16（DEFAULT_CONTENT_GAP） |

## 运行时标题（W10）

`setTitle` 运行时更新卡片标题：标题由 `paintComponent` 直接自绘（无标题子标签），
实现即改字段 + revalidate + repaint。null 按空串处理（对齐 Swing setText 惯例与构造器同口径）；
空标题即无头卡片（不绘标题栏、内容区顶置），标题栏出现/消失改变布局几何，故 revalidate 必须。

```java
import org.swelement.ui.AstCard;
import javax.swing.JPanel;

AstCard card = new AstCard("工单 WO-2609-018");
card.setContent(new JPanel());
card.setTitle("");                     // 切无头卡片（标题栏消失，内容区顶置）
card.setTitle("工单 WO-2609-018");     // 切回有头（布局几何随之）
String t = card.getTitle();            // → "工单 WO-2609-018"
```

## Card 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstCard | 带标题构造（默认边框、无阴影） | String title | — |
| AstCard | 兼容旧构造（shadowOnHover true→HOVER、false→NEVER） | String title, boolean bordered, boolean shadowOnHover | — |
| AstCard | 指定边框与阴影模式构造（shadow null 回落 NEVER） | String title, boolean bordered, Shadow shadow | — |
| setContent | 设置单个内容组件（内容由调用方接管） | JComponent c | void |
| setContent | 纵向堆叠多个内容组件并管理间距（空数组/含 null 抛 IAE） | JComponent... parts | void |
| setContentGap / getContentGap | 多内容间距（修改后自动重建堆叠） | int gap | void / int |
| setShadow / getShadow | 阴影模式（运行时切换，几何与首选尺寸同步） | Shadow s | void / Shadow |
| setTitle / getTitle | 运行时更新标题（W10：标题自绘，改字段 + revalidate + repaint；null 落空串即无头卡片，无头↔有头随之切换）/ 当前标题 | String title / — | void / String |
| addHeaderAction | 标题栏右侧添加操作按钮 | JComponent c | void |
| isHeadless / getTitle / isBordered | 无头卡片 / 标题 / 边框查询 | — | boolean / String / boolean |
| getContent / getContentContainer | 当前内容组件 / 内容容器（多参时为内部堆叠容器） | — | JComponent |
| setShadowElevation | 阴影层级（预留接口，当前无操作） | int level | void |

标题栏高度固定 48px；内容区四周内边距与首选尺寸均由主题间距 token 派生，最小尺寸 240×120。

## 自定义头部与正文内边距（W15-T3）

`setHeader(JComponent)` 把标题栏区整体替换为自定义头部（占满 48px 标题栏区；内置标题文字
不再绘制、`addHeaderAction` 操作区让位隐藏；头部样式由调用方自理）；`getHeader()` 读回；
`null` 摘除恢复默认标题栏。`setBodyPadding(Space)` / `setBodyPadding(Insets)` 正文内边距
双口（档位/逐边），`null` 清除回落主题档（getSpaceGroup()）——**双 overload 下裸传 null
编译歧义，须显式转型**：`setBodyPadding((Insets) null)` 或 `setBodyPadding((Space) null)`
（等效）。

```java
import org.swelement.core.theme.Space;
import org.swelement.ui.AstCard;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.FlowLayout;
import java.awt.Insets;

AstCard card = new AstCard("标题");
JPanel bodyPanel = new JPanel();
card.setContent(bodyPanel);

JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT));
header.add(new JLabel("自定义头部"));
card.setHeader(header);              // 自定义头部占满标题栏区
JComponent h = card.getHeader();     // -> header
card.setHeader(null);                // 摘除恢复默认标题栏

card.setBodyPadding(Space.LG);                       // 档位口
card.setBodyPadding(new Insets(20, 24, 20, 24));     // 逐边口（首选尺寸同源）
card.setBodyPadding((java.awt.Insets) null);         // 显式转型清除（裸 null 编译歧义）
