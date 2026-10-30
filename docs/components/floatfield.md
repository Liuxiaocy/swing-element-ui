# FloatField 浮动标签输入框

Material 浮动 label 惯例的单行输入框：无焦点且无内容时 label 以正常字号垂直居中占位，
获得焦点或已有内容时 label 上浮到顶部并缩小字号（y + 字号双通道 150ms 插值）。

## 基本用法

```java
import org.swelement.ui.AstFloatField;
import org.swelement.ui.AstIcon;

AstFloatField field = new AstFloatField("用户名");
field.setLeadingIcon(AstIcon.Type.USER);   // 前导图标（静态装饰，颜色随主题 token）
field.setText("ast");                      // 有内容 → label 上浮
field.setError("用户名不能为空");            // 错误态：红描边 + 底部红字（首选高度自动加一行）
field.clearError();                        // 清除错误态
String v = field.getText();
```

## 交互与视觉

- 点击组件任意区域（含 label 占位区）聚焦输入框；
- 错误态走 danger 系 token（描边 + 底部文字，对比度满足 WCAG AA，selfCheck 断言）；
- label 上浮动画走 anim.goTo 中断续接——快速点击进出不闪回重播。

## 尺寸档位

```java
import org.swelement.ui.AstFloatField;

AstFloatField f = new AstFloatField("备注");
f.setSize(AstFloatField.SIZE_LARGE);    // 总高 48
f.setSize(AstFloatField.SIZE_DEFAULT);  // 总高 44（默认档，S-5 豁免独立规格）
f.setSize(AstFloatField.SIZE_SMALL);    // 总高 40
```

44px 是浮动标签字段（含 label 行）的独立规格，不并入普通输入家族的 40/32/28 三档
（档位只在其上下各推一档 48/40，label 行/输入行/错误行随档位内边距联动）。

## 方法

| 方法 | 说明 |
|---|---|
| `AstFloatField(placeholder)` | 构造（placeholder 为浮动 label 文字） |
| `getText()` / `setText(t)` | 文本读写（null 按 "" 处理） |
| `setPlaceholder(p)` / `getPlaceholder()` | 浮动 label 文字 |
| `setLeadingIcon(AstIcon.Type)` / `getLeadingIcon()` | 前导图标 |
| `setError(msg)` / `clearError()` / `getError()` | 错误态（null 清除） |
| `setSize(int)` / `setSize(SizeTier)` | 尺寸档位（非法档抛 IAE；SizeTier 为类型安全入口） |
| `getSizeTier()` | 查询当前尺寸档位 |

自检：`java -ea -cp out org.swelement.ui.AstFloatField`
