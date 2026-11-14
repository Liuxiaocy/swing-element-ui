# CloseButton 关闭按钮

公共可点击的 × 关闭按钮：矢量符号 + 悬停颜色插值，供标签、输入框、对话框等可关闭场景统一复用。

## 基本用法

默认 20px 方形按钮，`setOnClose` 设定唯一关闭回调。

```java
import org.swelement.ui.AstCloseButton;

AstCloseButton close = new AstCloseButton();
close.setOnClose(new Runnable() { public void run() {
    System.out.println("已关闭"); // sample: skip
} });
```

## 关闭监听

除 `setOnClose`（清空后注册的唯一回调）外，也支持标准 `ActionListener` 增删。

```java
import org.swelement.ui.AstCloseButton;

AstCloseButton close = new AstCloseButton();
java.awt.event.ActionListener listener = new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) {
    System.out.println("关闭: " + e.getActionCommand()); // sample: skip
} };
close.addActionListener(listener);       // 注册监听
close.removeActionListener(listener);   // 移除指定监听
close.removeAllActionListeners();       // 移除全部监听
int count = close.getActionListeners().length;   // 当前监听器数量
```

点击按钮触发所有已注册监听器（ActionEvent 命令名为 "close"）；仅在可交互且启用状态下生效。

## 尺寸与颜色

构造时或运行时调整尺寸；× 颜色与悬停颜色可覆盖（默认取主题 token）。

```java
import org.swelement.ui.AstCloseButton;
import java.awt.Color;

AstCloseButton close = new AstCloseButton(16);   // 指定尺寸构造
close.setButtonSize(18);                         // 运行时调整尺寸（≤0 忽略）
close.setColor(new Color(0x909399));             // × 默认颜色
close.setHoverColor(new Color(0xF56C6C));        // 悬停颜色（插值过渡）
```

默认颜色为主题 textRegular、悬停色为 primaryTextDeep；父容器拉伸时字形仍按实际尺寸居中绘制，不变形。

## 交互状态

不可交互或不启用时不响应点击，且 `contains` 返回 false，不拦截父组件鼠标事件。

```java
import org.swelement.ui.AstCloseButton;

AstCloseButton close = new AstCloseButton();
close.setInteractive(false);              // 不响应点击、不拦截父组件事件
boolean hit = close.contains(10, 10);     // 此刻为 false
close.setInteractive(true);               // 恢复交互
close.setEnabled(false);                  // 禁用：渲染主题占位灰、取消悬停高亮
close.setAlpha(0.5f);                     // 整体透明度（自动钳制到 0.0~1.0）
boolean usable = close.isInteractive();   // 查询交互状态
```

`setAlpha` 供父组件做淡入淡出动画时驱动。

## 键盘操作（W11）

聚焦后 **Space / Enter 激活**——经 `doClick` 派发，与鼠标点击走同一 ActionListener 通道
（此前键盘按下无响应系审计缺陷，W11-T2 修复）；监听计数、禁用/不可交互守卫与鼠标路径
完全一致。

## CloseButton 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| size | 按钮边长（px） | int | > 0 | 20 |
| color | × 默认颜色 | Color | — | 主题 textRegular |
| hoverColor | 悬停颜色 | Color | — | 主题 primaryTextDeep |
| alpha | 整体透明度 | float | 0.0 ~ 1.0 | 1.0 |
| interactive | 可交互状态 | boolean | — | true |

## CloseButton 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstCloseButton | 默认尺寸（20px）构造 | — | — |
| AstCloseButton | 指定尺寸构造 | int size | — |
| addActionListener | 注册关闭事件监听 | ActionListener l | void |
| removeActionListener | 移除指定监听 | ActionListener l | void |
| removeAllActionListeners | 移除全部监听 | — | void |
| getActionListeners | 已注册监听器数组副本 | — | ActionListener[] |
| setOnClose | 设定唯一关闭回调（替换全部监听，null 清除） | Runnable r | void |
| setColor / setHoverColor | × 颜色 / 悬停颜色 | Color c | void |
| setAlpha | 整体透明度（钳制到 [0, 1]） | float a | void |
| setInteractive / isInteractive | 交互开关（false 时不拦截父组件事件） | boolean b | void / boolean |
| setButtonSize | 运行时调整尺寸（≤0 忽略） | int s | void |
| setEnabled | 启用/禁用（禁用取消悬停高亮） | boolean b | void |
