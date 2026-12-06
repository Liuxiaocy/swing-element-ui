# Switch 开关

> 📖 方法级 API 参考：[input-select-tree](../api/input-select-tree.md)

表示两种相互对立的状态间的切换。

## 基本用法

基础的开关用法。

![基本用法](../screenshots/switch-default.png)

```java
import org.swelement.ui.AstSwitch;

// 创建开关
AstSwitch switch1 = new AstSwitch();
```

## 禁用状态

禁用状态的开关。

![禁用状态](../screenshots/switch-disabled.png)

```java
import org.swelement.ui.AstSwitch;

// 禁用开关
AstSwitch disabledSwitch = new AstSwitch();
disabledSwitch.setEnabled(false);
```

## 文字描述

`setActiveText` / `setInactiveText` 设置旁注文字：**开关固定居左、文字固定居右，内容随状态切换**（开态显示 activeText、关态显示 inactiveText——避免文字与开关互换位置的跳动感）。首选宽随较宽侧文字自动预留（不随选中态抖动）；传 `null` 清除；无障碍名优先读当前侧旁注。

```java
import org.swelement.ui.AstSwitch;

AstSwitch sw = new AstSwitch();
sw.setActiveText("夜间模式");     // 开态显示在右侧
sw.setInactiveText("日间模式");   // 关态显示在右侧（内容切换）
```

## 内嵌文字（inline-prompt）

`setInlinePrompt(true)` 开启内嵌变体：文字**显示在轨道点内**与滑块相反一侧（白墨小字，典型单字「开/关」），轨道外不再绘制；同侧内置图标让位；首选宽回到 48。

```java
import org.swelement.ui.AstSwitch;

AstSwitch sw = new AstSwitch();
sw.setInlinePrompt(true);
sw.setActiveText("开");
sw.setInactiveText("关");
```

## 自定义图标

`setActiveIcon` / `setInactiveIcon` 设置内置图标：开态图标画在轨道**左侧空白区**（滑块在右）、关态画在**右侧空白区**（滑块在左），白色墨。传 `null` 清除。内嵌文字开启时同侧图标让位。

```java
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstSwitch;

AstSwitch sw = new AstSwitch();
sw.setActiveIcon(AstIcon.Type.EYE);       // 开态：轨道左空白区
sw.setInactiveIcon(AstIcon.Type.EYE_OFF); // 关态：轨道右空白区
```

## 加载状态

`setLoading(true)` 进入加载态：滑块上叠加**连续旋转**的加载标记（disabledInk 墨系），视觉**向禁用态看齐**（轨道/滑块整体淡出，与正常开关有区分），并**阻止一切交互翻转**（点击 / 拖拽落定 / 键盘；与 beforeChange 的单次 veto、`setEnabled` 的禁用语义相互独立）。程序式 `setSelected` 不受约束。

```java
import org.swelement.ui.AstSwitch;

AstSwitch sw = new AstSwitch();
sw.setSelected(true);
sw.setLoading(true);    // 加载中：交互被阻止，等异步结果回来后 setLoading(false) 恢复
```

## Switch 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| active-text | 开态旁注文字（null 清除） | String | — | — |
| inactive-text | 关态旁注文字（null 清除） | String | — | — |
| inline-prompt | 内嵌文字变体（文字显示在轨道点内） | boolean | — | false |
| active-icon | 开态内置图标（null 清除） | AstIcon.Type | — | — |
| inactive-icon | 关态内置图标（null 清除） | AstIcon.Type | — | — |
| loading | 加载态（旋转加载标记 + 类禁用淡出 + 交互阻止） | boolean | — | false |
| — | — | — | — | — |

## 翻转前拦截（W13-T3）

`setBeforeChange(Predicate<Boolean>)` 设置翻转前拦截谓词（Element UI before-change 口径）：入参为**拟翻转到的目标状态**（true=开 / false=关），返回 true 放行本次翻转、返回 false 拦截——该次翻转不发生（状态、ItemListener / `addChangeListener` 回调均不变）。**五路翻转入口，前三路拦截、后两路不约束（javadoc 写死）**：鼠标点击、拖拽落定（被拒时滑块动画弹回原侧）、键盘空格 / Enter（`doClick()` 为键盘激活/用户点击的程序等价入口，归交互翻转面）受拦；程序式 `setSelected(boolean)` 与 `setFormValue(String)` 照常翻转。拟翻转目标与当前状态相同时本就不翻转、不询问谓词。**veto ≠ 禁用**（与 `setEnabled` 区分）：拦截是**单次**否决当次翻转，不改变 enabled——veto 后下一次放行的翻转照常发生；禁用是持续态（一切交互翻转均不发生），但两者对程序式设置均无约束。null 清除拦截。

```java
import org.swelement.ui.AstSwitch;

AstSwitch sw = new AstSwitch();
sw.setBeforeChange(target -> !target);   // 拟翻转「开」一律拦截（单次否决，状态停原侧）
sw.setSelected(false);                   // 程序式：不经拦截窗口，照常翻转
sw.setBeforeChange(null);                // null = 清除拦截（既有行为）
```

## Switch 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| isSelected | 获取开关状态 | — | boolean |
| setSelected | 设置开关状态 | boolean b | void |
| setActiveText / getActiveText | 设置 / 查询开态旁注文字（null 清除；旁注模式 pref 预留较宽侧） | String t | void / String |
| setInactiveText / getInactiveText | 设置 / 查询关态旁注文字（null 清除） | String t | void / String |
| setInlinePrompt / isInlinePrompt | 设置 / 查询内嵌文字变体（文字画在轨道点内，pref 回 48；同侧图标让位） | boolean b | void / boolean |
| setActiveIcon / getActiveIcon | 设置 / 查询开态内置图标（null 清除） | AstIcon.Type icon | void / AstIcon.Type |
| setInactiveIcon / getInactiveIcon | 设置 / 查询关态内置图标（null 清除） | AstIcon.Type icon | void / AstIcon.Type |
| setLoading / isLoading | 设置 / 查询加载态（旋转加载标记 + 类禁用淡出 + 交互全阻止；程序 setSelected 不受限） | boolean b | void / boolean |
| setBeforeChange | 翻转前拦截谓词（W13-T3：入参=拟翻转目标态，false 否决当次翻转；前三路〔点击/拖拽落定/键盘〕受拦、程序式不约束；veto ≠ 禁用；null 清除） | Predicate&lt;Boolean&gt; guard | void |
| getBeforeChange | 查询当前拦截谓词（null = 无拦截） | — | Predicate&lt;Boolean&gt; |
| addChangeListener | 注册变更监听（B6 反馈补）——任何值变化（交互/拖动或程序 set）回调新值；弱引用（匿名 lambda 请保持外部引用）；EDT 约定同 Swing | Consumer<Boolean> l | void |
| removeChangeListener | 注销变更监听 | Consumer<Boolean> l | void |

```java
import org.swelement.ui.AstSwitch;
import java.util.function.Consumer;

AstSwitch sw = new AstSwitch();
Consumer<Boolean> onChange = v -> System.out.println("开关: " + v);   // 持有引用（弱引用防泄漏）
sw.addChangeListener(onChange);
sw.setSelected(true);   // 回调 v=true（含滑块拖动路径）
```
