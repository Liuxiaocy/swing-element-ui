# Button 按钮

常用的操作按钮。

## 基本用法

基础的按钮用法。

![基本用法](../screenshots/button-default.png)

```java
import org.swelement.ui.AstButton;

// 默认按钮
AstButton defaultBtn = new AstButton("默认按钮");

// 主要按钮
AstButton primaryBtn = new AstButton("主要按钮", AstButton.PRIMARY, false);

// 成功按钮
AstButton successBtn = new AstButton("成功按钮", AstButton.SUCCESS, false);

// 警告按钮
AstButton warningBtn = new AstButton("警告按钮", AstButton.WARNING, false);

// 危险按钮
AstButton dangerBtn = new AstButton("危险按钮", AstButton.DANGER, false);

// 信息按钮
AstButton infoBtn = new AstButton("信息按钮", AstButton.INFO, false);
```

## 朴素按钮

朴素风格的按钮。

![朴素按钮](../screenshots/button-plain.png)

```java
import org.swelement.ui.AstButton;

// 朴素主要按钮
AstButton plainPrimary = new AstButton("朴素 主要", AstButton.PRIMARY, true);

// 朴素成功按钮
AstButton plainSuccess = new AstButton("朴素 成功", AstButton.SUCCESS, true);

// 朴素警告按钮
AstButton plainWarning = new AstButton("朴素 警告", AstButton.WARNING, true);

// 朴素危险按钮
AstButton plainDanger = new AstButton("朴素 危险", AstButton.DANGER, true);

// 朴素信息按钮
AstButton plainInfo = new AstButton("朴素 信息", AstButton.INFO, true);
```

## 焦点态

聚焦时描边**只变色、不变宽**（恒 1px，不叠加更粗的描边或光环）。聚焦墨按「类型 × 朴素 × 主题」一次
选定，hover / 按下期间不变：

- 默认按钮：主色派生墨（灰边变蓝边，与输入框家族的聚焦描边一致）
- 其余类型：取「常态 / hover / 按下三态下，聚焦前后边框颜色差都最明显」且对页面底可辨的颜色——
  实心按钮的描边本就与底同色、朴素彩色按钮的描边 hover 时转深色变体，聚焦环须在每种状态下都
  与当时的边框明显不同。浅色主题：主要按钮为深色外框、成功 / 警告 / 危险 / 信息按钮为品牌蓝；
  暗色主题：实心按钮为白色外框、朴素主要按钮为中性灰、其余朴素按钮为品牌蓝
- 文字按钮与链接按钮平时无边框，聚焦时另画 1px 焦点描边（唯一焦点载体）
- 禁用态不画聚焦描边

## 禁用状态

禁用状态的按钮。

![禁用状态](../screenshots/button-disabled.png)

```java
import org.swelement.ui.AstButton;

// 禁用主要按钮
AstButton disabledPrimary = new AstButton("禁用-主要", AstButton.PRIMARY, false);
disabledPrimary.setEnabled(false);

// 禁用朴素按钮
AstButton disabledPlain = new AstButton("禁用-朴素", AstButton.PRIMARY, true);
disabledPlain.setEnabled(false);

// 禁用默认按钮
AstButton disabledDefault = new AstButton("禁用-默认", AstButton.DEFAULT, false);
disabledDefault.setEnabled(false);
```

## Button 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| text | 按钮文字 | String | — | — |
| type | 按钮类型 | int | DEFAULT / PRIMARY / SUCCESS / WARNING / DANGER / INFO | DEFAULT |
| plain | 是否朴素按钮 | boolean | — | false |
