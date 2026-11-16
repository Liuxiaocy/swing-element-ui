# Popover 气泡卡片

点击触发器（或悬停）后弹出的带标题卡片浮层。与 Tooltip 的区别：Popover 容纳富内容
（任意 JComponent），默认点击触发、不随鼠标移开消失。卡片为浮层表面圆角卡：36px
标题栏（粗体 + 底部分隔线）+ 内容区（16px 内边距）。

## 基本用法

构造时给出标题、内容组件与弹出方向；默认自带一个 PRIMARY 触发按钮，第四参可定制
按钮文字。再次点击触发器、点击卡片外部或调用 `hidePopover()` 关闭。

```java
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstPopover;

JPanel tip = new JPanel();
tip.add(new JLabel("卡片里可放任意组件：表格、表单、图文…"));

AstPopover pop = new AstPopover("操作提示", tip, org.swelement.core.AnimatedPopup.Direction.BELOW, "点我");

JFrame frame = new JFrame();
frame.add(pop);
frame.setSize(480, 320);
frame.setVisible(true);
```

## 既有组件作触发器

`wrap` 静态方法把一个既有 JComponent 作为触发器（自动接管其鼠标 / 按钮事件），返回
配置好的实例；也可用 `showPopover` / `toggle` 程序化开合。

```java
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstPopover;

JButton trigger = new JButton("更多");
JPanel card = new JPanel();
card.add(new JLabel("富内容卡片"));

AstPopover pop = AstPopover.wrap(trigger, "更多操作", card, org.swelement.core.AnimatedPopup.Direction.RIGHT);

pop.showPopover();     // 程序化打开（已打开则不重复）
pop.hidePopover();     // 带动画关闭
boolean opened = pop.isOpen();
```

## 悬停触发

`setTrigger(Trigger.HOVER)` 切换为悬停模式：停驻 200ms 显示，移开 120ms 后隐藏
（与 Tooltip 同节奏）。

```java
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstPopover;

JPanel tip = new JPanel();
tip.add(new JLabel("悬停查看说明"));

AstPopover hoverPop = new AstPopover("说明", tip, org.swelement.core.AnimatedPopup.Direction.ABOVE);
hoverPop.setTrigger(AstPopover.Trigger.HOVER);   // 默认为 CLICK
```

## Popover 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| title | 卡片标题（超长省略号截断；打开中修改即时刷新） | String | 非空 | —（必填） |
| body | 卡片内容（任意 JComponent；打开中修改即时刷新） | JComponent | 非空 | —（必填） |
| dir | 弹出方向 | AnimatedPopup.Direction | ABOVE / BELOW / LEFT / RIGHT（窗口内放不下自动翻转 / 钳制） | —（必填） |
| triggerText | 默认触发按钮文字 | String | — | "Popover" |
| trigger | 触发方式 | Trigger | CLICK / HOVER | CLICK |

## Popover 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstPopover | 构造（默认触发按钮） | String title, JComponent body, AnimatedPopup.Direction dir | — |
| AstPopover | 构造（定制触发按钮文字） | String title, JComponent body, AnimatedPopup.Direction dir, String triggerText | — |
| wrap | 用既有组件作触发器 | JComponent invoker, String title, JComponent body, AnimatedPopup.Direction dir | AstPopover |
| setTrigger / getTrigger | 触发方式（null 抛 IAE） | Trigger t | void / Trigger |
| setTitle / getTitle | 卡片标题（null 抛 IAE） | String t | void / String |
| setBody / getBody | 卡片内容（null 抛 IAE） | JComponent b | void / JComponent |
| showPopover | 显示气泡（已打开则不重复显示） | 无 | void |
| hidePopover | 隐藏气泡（带动画） | 无 | void |
| toggle | 切换显示 / 隐藏 | 无 | void |
| isOpen | 查询打开状态 | 无 | boolean |

自检：java -ea -cp out org.swelement.ui.AstPopover


## 高级交互（2026-10-23）

- **延迟 token 化**：hover 显示/隐藏延迟走主题 `getDelayPopoverShow()/getDelayPopoverHide()`（默认 200/120ms）；实例覆盖 `setShowDelay(int)` / `setHideDelay(int)`（负数抛 IAE）。

## 虚拟锚与 open 事件（W14-T6）

`showPopover(JComponent anchor, Rectangle area)` **虚拟锚** SPI（与 `AstPopconfirm.showPopconfirm(...)` 统一，javadoc 互指）：程序化把卡片弹到指定锚定区——anchor 为逻辑锚（定位基准与上下文监听宿主，如表格行内组件）、area 为命中区（**anchor 坐标系**，覆盖 anchor 自身 bounds 作为弹出基准——组件无需入行布局）；已打开 no-op；锚不在窗口层级回落 `showPopover()` 内部触发器锚定；定位经 PopupPositioner（方向回退链 + 窗口内钳制同方向模式）；null anchor/area 抛 IAE。`addOpenChangeListener(Consumer<Boolean>)` / `removeOpenChangeListener(...)`：open 状态回调（true/false）——编程 show/hide、CLICK/HOVER、外部点击/Esc dismiss、虚拟锚路径**集中 fire 各恰一次**（重复 show/hide 无翻转不 fire；hidePopover 淡出中 dismiss 经 `if (open)` 守卫防双触发；add(null) IAE；快照广播逐监听器异常隔离留痕）。`setOnShow(Runnable)` / `setOnHide(Runnable)`：open 翻转钩子（null 清除；onHide 含 dismiss 路径）。

```java
import java.awt.Rectangle;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import org.swelement.core.AnimatedPopup;
import org.swelement.ui.AstPopover;

JFrame frame = new JFrame();
JButton rowBtn = new JButton("行内按钮");
JPanel canvas = new JPanel();
canvas.add(rowBtn);
frame.setContentPane(canvas);   // 锚须在窗口层级；AstPopover 本体无需入行布局（虚拟锚场景）
AstPopover pop = new AstPopover("工单详情", new JPanel(), AnimatedPopup.Direction.BELOW, "气泡卡片");
pop.addOpenChangeListener(new java.util.function.Consumer<Boolean>() {
    public void accept(Boolean open) { System.out.println("open=" + open); }   // 全部翻转路径集中 fire
});
pop.showPopover(rowBtn, new Rectangle(rowBtn.getSize()));   // 弹到指定锚定区（锚坐标系）
pop.hidePopover();
```
