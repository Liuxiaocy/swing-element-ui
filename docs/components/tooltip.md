# Tooltip 提示

文字提示气泡：通过静态 `attach` 为任意 JComponent 绑定文案与方向 / 主题，悬停停驻
300ms 后显示，移开 / 按下即隐藏。所有气泡共享一个全局弹层（避免每次 hover 创建
HeavyWeight Window）；同一组件重复绑定会先自动解绑旧绑定。

## 基本用法

两参 `attach`：默认下方弹出 + 深色效果。`detach` 解除绑定（停计时器、移除监听、
隐藏气泡）。

```java
import javax.swing.JButton;
import javax.swing.JFrame;
import org.swelement.ui.AstTooltip;

JButton saveBtn = new JButton("保存");

AstTooltip.attach(saveBtn, "点此保存当前工单");

JFrame frame = new JFrame();
frame.add(saveBtn);
frame.setSize(320, 200);
frame.setVisible(true);

AstTooltip.detach(saveBtn);   // 不再需要时解除绑定
```

## 方向与主题效果

四参 `attach` 指定方向与效果：DARK 深底白字（默认），LIGHT 浮层底 + 主题文字 + 边框
（适合浅色容器内强调）。静态文案气泡宽上限 320px，超宽省略号截断。

```java
import javax.swing.JButton;
import org.swelement.ui.AstTooltip;

JButton editBtn = new JButton("编辑");
JButton helpBtn = new JButton("帮助");

AstTooltip.attach(editBtn, "编辑内容", org.swelement.core.AnimatedPopup.Direction.RIGHT);
AstTooltip.attach(helpBtn, "查看操作手册", org.swelement.core.AnimatedPopup.Direction.BELOW, AstTooltip.Effect.LIGHT);
```

## 动态文案

`attachDynamic` 挂载 Provider：悬停停驻到期时按当前悬停点解析文案，返回 null 表示
该点无提示（不弹）。组件内移动即收起并重新停驻计时，条目 / 尺寸变更天然免失效；
动态文案按文本宽放开气泡宽上限（不省略）。

```java
import javax.swing.JPanel;
import org.swelement.ui.AstTooltip;

JPanel canvas = new JPanel();

// 悬停点 → 文案；null = 该点不弹
AstTooltip.attachDynamic(canvas, point -> point.x < 40 ? "左半区提示" : null);

// 也可指定方向与效果
JPanel legend = new JPanel();
AstTooltip.attachDynamic(legend, point -> "图例说明", org.swelement.core.AnimatedPopup.Direction.ABOVE, AstTooltip.Effect.LIGHT);
```

## Tooltip 属性

attach 绑定属性（AstTooltip 为静态工具类，无实例状态）：

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| text | 提示文本 | String | 非空；气泡宽上限 320px，超宽省略 | —（必填） |
| dir | 弹出方向 | AnimatedPopup.Direction | ABOVE / BELOW / LEFT / RIGHT / TOP_CENTER / BOTTOM_RIGHT_CORNER | BELOW |
| effect | 主题效果 | Effect | DARK / LIGHT | DARK |
| provider | 动态文案解析器（悬停点 → 文案） | Function<Point, String> | 返回 null = 该点不弹 | —（attachDynamic 必填） |

## Tooltip 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| attach | 绑定提示（默认下方 + 深色） | JComponent target, String text | void |
| attach | 绑定提示（指定方向） | JComponent target, String text, AnimatedPopup.Direction dir | void |
| attach | 绑定提示（指定方向 + 效果；重复绑定先自动解绑） | JComponent target, String text, AnimatedPopup.Direction dir, Effect effect | void |
| attachDynamic | 绑定动态文案（默认下方 + 深色） | JComponent target, Function<Point, String> provider | void |
| attachDynamic | 绑定动态文案（指定方向 + 效果） | JComponent target, Function<Point, String> provider, AnimatedPopup.Direction dir, Effect effect | void |
| detach | 解除绑定 | JComponent target | void |

target / text / dir / effect / provider 为 null 均抛 IllegalArgumentException。需要
富内容（组件级）浮层用 AstPopover 或 AstRichTooltip。

自检：java -ea -cp out org.swelement.ui.AstTooltip


## 高级交互（2026-10-23）

- **延迟 token 化**：显示延迟走主题 `getDelayTooltipShow()`（默认 300ms）；全局覆盖 `AstTooltip.setShowDelay(int)` / `resetShowDelay()`（负数抛 IAE）。

## manual 编程式提示（W14-T6）

`show(JComponent target, String text)`：手动显示提示——共享弹层直挂，**生命周期完全由调用方控制**（互斥契约：manual 显示期悬停宿主不抢弹层——schedule 与 show 双守卫；悬停退出路径〔mouseExited/mousePressed〕同样让位——不提前收起、不遗留互斥悬挂态）；`hide()` 收起共享弹层**无论 manual 或悬停来源**并解除 manual 占用（单例下 hide 即全局收起，之后悬停驱动自动恢复）；`isShowing()` = 共享弹层已挂载（含淡出动画期间——parent 非 null 即 true）。`show(null, …)` / `show(comp, null)` 抛 IAE；目标离层（不在窗口层级）静默忽略。五参 `attachDynamic(target, provider, dir, effect, anchor)` 由包私有提 **public**（四参公开版本本就委托它——provider 动态文案 + 方位 + 效果 + 锚定矩形全量自定义；provider null 抛 IAE）。

```java
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import org.swelement.ui.AstTooltip;

JFrame frame = new JFrame();
JButton save = new JButton("保存");
JPanel canvas = new JPanel();
canvas.add(save);
frame.setContentPane(canvas);             // 目标须在窗口层级（离层目标 show 静默忽略）
AstTooltip.attach(save, "悬停提示");      // 悬停驱动（同件可兼 manual——互斥由占用保证）
AstTooltip.show(save, "手动提示");        // manual：生命周期由调用方控制（悬停不抢弹层）
boolean showing = AstTooltip.isShowing(); // true（含淡出动画期间）
AstTooltip.hide();                       // 全局收起（manual 占用解除，悬停自动恢复）
```
