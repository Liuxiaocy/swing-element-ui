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
- 其余类型（2026-11-28 用户裁定「用按钮颜色相关」）：聚焦环 = **类型色压暗 0.7**——与按钮
  同色系，对亮色填充（类型色原色，见下）与朴素态类型色描边均明显可辨（RGB 距离 ≥60），
  对页面底双主题 ≥3:1；hover / 按下期间恒定
- 文字按钮与链接按钮平时无边框，聚焦时另画 1px 焦点描边（唯一焦点载体）
- 禁用态不画聚焦描边

## 颜色（2026-11-28 用户裁定「统一提亮」）

实心类型按钮底色 = **类型色原色**（primary #409EFF / success #67C23A / warning #E6A23C /
danger #F56C6C / info #909399）配白字——与 Element UI 观感一致；白字走「实心填充白字豁免」
（视觉惯例例外，见 component-design-guidelines §1.5），不再压暗派生。hover 提亮 0.2 /
按下压暗 0.78（Element 同款层次）。朴素（plain）态配色不变，仍全 AA。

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
