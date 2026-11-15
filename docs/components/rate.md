# Rate 评分

星星评分组件：支持自定义星数、半星、hover 预览、只读模式与再次点击清除，已选星金色填充。

## 基本用法

指定最大星数与是否允许半星；无参构造为 5 星整星。

```java
import org.swelement.ui.AstRate;

AstRate rate = new AstRate();              // 5 星，不允许半星
rate.setValue(3);
AstRate half = new AstRate(5, true, 3.5f); // 允许半星，初始 3.5
float v = half.getValue();
```

## 半星与 hover 预览

允许半星时点击星的左半 / 右半分别给 `x.5` / `x` 分；鼠标悬停实时预览目标分值（不改变实际值，离开恢复），悬停星带 1.12 倍缩放动画。星间缝隙为死区，划过或点击不会误清评分。

```java
AstRate rate = new AstRate(10, true);      // 10 星制，允许半星
rate.setValue(7.5f);                       // 半星模式下必须是 0.5 的倍数
java.util.function.Consumer<Float> onScore = v -> { /* 评分变化处理 */ };   // 强引用持有（弱引用多播）
rate.addValueListener(onScore);            // A5 弱引用多播；旧单槽 setValueListener 已弃用
```

## 只读与清除

`setReadOnly(true)` 后用户交互无效（仍可程序设值）；点击当前分值同值再点一次即清除为 0。

```java
AstRate rate = new AstRate(5, false, 4);
rate.setReadOnly(true);   // 展示态，交互无效
float v = rate.getValue();
```

## 只读展示值（W13-T3）

只读态下 `setDisplayValue(float)` 设置**展示覆盖值**：[0, max] 内任意小数合法——写入独立字段（另立存储、绕过 `setValue` 的 0.5 步进校验；非只读态调用、值越界或 NaN 抛 IAE）。绘制按半星粒度取档（3.7 → 三颗全星 + 第四颗半星，与 3.5 真值逐像素一致），AccessibleName 精确展示任意小数（「3.7 星」）。`getValue()` / `getFormValue()` 不受影响（仍返回真实评分值）；退出只读（`setReadOnly(false)`）联动清除展示覆盖。

```java
import org.swelement.ui.AstRate;

AstRate rate = new AstRate(5, false, 5f);
rate.setReadOnly(true);
rate.setDisplayValue(3.7f);   // 展示 3.7（半星取档绘制）；真实评分仍 5（getFormValue() == "5"）
rate.setReadOnly(false);      // 退出只读：展示覆盖联动清除，回真实值 5
```

## 星大小与档位

`setStarSize` 直接指定像素（12-48）；`setSize` 按档位取星大小 30 / 24 / 18。

```java
AstRate rate = new AstRate();
rate.setStarSize(36);
rate.setSize(AstRate.SIZE_LARGE);   // 星大小 30 / 24 / 18（三档）
rate.setSize(org.swelement.core.theme.SizeTier.SMALL);   // 类型安全枚举入口
```

## 表单集成

组件实现 `FormValueProvider`：取值为数字串（整数 `"4"`、半星 `"3.5"`），可直接 `AstForm.addField("评分", rate, ...)`；写回时解析数字串并钳制到 `[0, max]`、对齐步进（半星模式对齐最近 0.5 倍数），null 或不可解析值静默忽略。

```java
AstRate rate = new AstRate(5, true);
rate.setFormValue("3.7");     // 对齐最近半星 → 3.5
rate.setFormValue("9");       // 越界钳制到 max=5
String value = rate.getFormValue();   // "5"
```

## Rate 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| max | 最大星数（构造时设定） | int | 1 - 20 | 5 |
| allowHalf | 是否允许半星（构造时设定） | boolean | — | false |
| value | 当前评分值 | float | 0 - max（半星须为 0.5 倍数） | 0 |
| readOnly | 只读模式（交互无效） | boolean | — | false |
| starSize | 星星像素大小 | int | 12 - 48 | 24 |

## Rate 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstRate | 创建 5 星评分组件（不允许半星，初始 0） | — | 构造器 |
| AstRate | 创建指定星数的评分组件 | int max, boolean allowHalf | 构造器 |
| AstRate | 创建评分组件并指定初始值 | int max, boolean allowHalf, float initialValue | 构造器 |
| getValue | 获取当前评分值 | — | float |
| setValue | 设置评分值（越界或不符合步进抛 IAE，触发监听器） | float v | void |
| addValueListener / removeValueListener | 注册 / 注销评分变化监听（A5 弱引用多播，注册序触发；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） | Consumer&lt;Float&gt; l | void |
| setValueListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addValueListener / removeValueListener | Consumer&lt;Float&gt; l | void |
| setReadOnly | 设置只读模式（false 联动清除 setDisplayValue 展示覆盖） | boolean ro | void |
| setDisplayValue | 只读展示值（W13-T3：[0,max] 任意小数另立存储——绕过 setValue 0.5 步进断言；绘制半星取档、a11y 精确展示；真实评分与表单值不受影响；非只读态调用/越界/NaN 抛 IAE） | float v | void |
| setStarSize | 设置星星像素大小（越界抛 IAE） | int s | void |
| setSize | 尺寸档位（星大小 30 / 24 / 18；int 或 SizeTier 枚举） | int t 或 SizeTier tier | void |
| getFormValue | 表单取值（整数不带小数点，半星一位小数） | — | String |
| setFormValue | 表单值写回（钳制到 [0, max] 并对齐步进；脏数据静默忽略） | String value | void |


## 高级交互（2026-10-23）

- **方向键盘**：←/→ 评分 ∓1（钳 0~max，无环绕）。
