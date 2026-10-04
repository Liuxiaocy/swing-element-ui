# Divider 分割线

区隔内容区域的分割线：支持水平/垂直方向、带文字（左/中/右对齐）与虚线模式。

## 基本用法

指定方向创建分割线，水平线高 1px，垂直线宽 1px。

```java
import org.swelement.ui.AstDivider;

AstDivider horizontal = new AstDivider(AstDivider.HORIZONTAL);
AstDivider vertical = new AstDivider(AstDivider.VERTICAL);
```

## 带文字的分割线

文字打断线条并以挖底背景避免线穿字，支持三种对齐（仅水平方向有效）。

```java
import org.swelement.ui.AstDivider;

AstDivider left = new AstDivider(AstDivider.HORIZONTAL, "左侧标题", AstDivider.ALIGN_LEFT);
AstDivider center = new AstDivider(AstDivider.HORIZONTAL, "居中标题", AstDivider.ALIGN_CENTER);
AstDivider right = new AstDivider(AstDivider.HORIZONTAL, "右侧标题", AstDivider.ALIGN_RIGHT);

center.setText("换一个标题");                  // 运行时改文字（null 为纯线条）
center.setAlign(AstDivider.ALIGN_LEFT);       // 运行时改对齐（非法值抛 IAE）
```

带文字时首选高度 24px，文字超宽自动省略号截断；文字色与挖底背景经对比度断言校验。

## 虚线模式

实线与虚线（4-3 节拍）可切换，水平垂直均支持。

```java
import org.swelement.ui.AstDivider;

AstDivider dashed = new AstDivider(AstDivider.HORIZONTAL, "虚线", AstDivider.ALIGN_CENTER);
dashed.setDashed(true);   // 虚线模式

AstDivider dashedV = new AstDivider(AstDivider.VERTICAL);
dashedV.setDashed(true);  // 垂直虚线
```

## 自定义颜色

线色与文字色默认取主题 token（borderBase / textRegular），可整体覆盖。

```java
import org.swelement.ui.AstDivider;
import java.awt.Color;

AstDivider divider = new AstDivider(AstDivider.HORIZONTAL, "标题", AstDivider.ALIGN_CENTER);
divider.setLineColor(new Color(0xDCDFE6));    // 线条颜色（null 抛 IAE）
divider.setTextColor(new Color(0x303133));    // 文字颜色（null 抛 IAE）
```

## Divider 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| direction | 分割方向 | int | HORIZONTAL、VERTICAL | 必填 |
| text | 分割线文字（仅水平有效） | String | — | null（纯线条） |
| align | 文字对齐方式 | int | ALIGN_LEFT、ALIGN_CENTER、ALIGN_RIGHT | ALIGN_CENTER |
| dashed | 虚线模式 | boolean | — | false |
| lineColor | 线条颜色 | Color | — | 主题 borderBase |
| textColor | 文字颜色 | Color | — | 主题 textRegular |

## Divider 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstDivider | 指定方向构造（无文字） | int direction | — |
| AstDivider | 带文字构造（居中对齐） | int direction, String text | — |
| AstDivider | 指定方向、文字、对齐构造（direction/align 非法抛 IAE） | int direction, String text, int align | — |
| setText | 设置文字（null 为纯线条） | String t | void |
| setAlign | 设置对齐方式（非法值抛 IAE） | int a | void |
| setDashed | 虚线开关 | boolean d | void |
| setLineColor | 设置线条颜色（null 抛 IAE） | Color c | void |
| setTextColor | 设置文字颜色（null 抛 IAE） | Color c | void |
