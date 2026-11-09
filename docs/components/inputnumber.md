# InputNumber 数字输入框

带 +/- 步进按钮的数字输入组件：支持 min/max/step、小数精度、长按加速、键盘上下箭头步进，越界自动钳制。

## 基本用法

通过构造器指定范围、步进与初始值。

```java
import org.swelement.ui.AstInputNumber;

AstInputNumber count = new AstInputNumber(0, 100, 1, 0);       // [0,100]，步进 1，初始 0
count.setValue(50);
AstInputNumber weight = new AstInputNumber(0, 10, 0.5, 0.0, 1); // 精度重载：步进 0.5，1 位小数
double v = weight.getValue();
```

## 步进与监听

点击 +/- 按钮按 `step` 步进；长按 500ms 后每 100ms 自动步进（加速）；键盘上 / 下箭头同样步进。输入框失焦或回车时提交解析，非法输入恢复原值；越界值钳制到 `[min, max]`，并按 `precision` 归一（保证「显示 = 取值」）。

值变化监听走 `addValueListener` / `removeValueListener`（A5 弱引用多播：多处订阅互不覆盖，按注册序触发）。**弱引用持有**——监听器须保持强引用（实际工程存为页面/控制器字段），匿名 lambda 直接传入且无外部引用会被 GC 后静默失效；旧单槽 `setValueListener` 已弃用（行为不变）。

```java
AstInputNumber num = new AstInputNumber(0, 100, 1, 0);
java.util.function.Consumer<Double> onValue = v -> System.out.println("值: " + v);   // 强引用持有（弱引用多播）
num.addValueListener(onValue);
num.setValue(120);      // 越界自动钳制为 100
num.setValue(3.7);      // 精度 0 时归一为 4.0
num.removeValueListener(onValue);   // 成对注销
```

## 尺寸档位

三档控件高度 40 / 32 / 28，档位联动字体与步进按钮尺寸。

```java
AstInputNumber num = new AstInputNumber(0, 100, 1, 0);
num.setSize(AstInputNumber.SIZE_LARGE);
num.setSize(org.swelement.core.theme.SizeTier.SMALL);   // 类型安全枚举入口，等价 int 档位
```

## 禁用与表单集成

组件实现 `FormValueProvider` / `FormInvalidMarker`：可直接 `AstForm.addField("数量", num, ...)` 参与校验与取值，整数取值返回干净整数串（如 `"50"` 而非 `"50.0"`）。`setDisabled(true)` 与标准 `setEnabled(false)` 两条入口状态一致，禁用时文本框与步进按钮均不可交互、键盘步进被拒绝。

```java
AstInputNumber num = new AstInputNumber(0, 100, 1, 0);
num.setFormValue("66");       // 字符串写回（解析失败设为 0）
String value = num.getFormValue();
num.setInvalid(true);         // 校验失败红框
num.setDisabled(true);        // 禁用
num.setEnabled(true);         // 重新启用
```

## 焦点直达（A1）

`requestFocusInWindow()` 等焦点五件套转发内层数字文本框（`requestFocus()` 为 void，其余返回
boolean，同 Swing 原签名）；外层容器不再是 Tab 停靠点，Tab 直达文本框；点击外层空隙（内边距等装饰区）
即进入输入，±步进按钮点击仍是步进语义、不转发聚焦。回车/失焦提交解析沿用既有口径，值变化走
`addValueListener`（弱引用多播，A5；旧单槽 `setValueListener` 已弃用），故不提供 `addActionListener`。

- **Enter 由数字框消费**：数字框获焦时 Enter 被既有回车提交通道（commitText 解析提交）消费，先于外层/窗口级
  Enter 绑定与 JRootPane 默认按钮——光标在数字框内按 Enter 只提交数值，不会触发对话框 Enter=确认或默认按钮。
  A1 前外层自身可持焦（Tab 先停外层空壳、对组件编程聚焦落在外层），此时 Enter 不经 commitText、落到窗口级
  绑定；A1 后焦点总落在内层数字框，这条消费路径成为常态。
- **滚轮步进随 A1 真正可用**：滚轮守卫判定组件 `isFocusOwner()`。A1 前内层数字框获焦时外层返回 false、滚轮
  不响应（仅 Tab 停在外层空壳时生效）；A1 镜像内层后守卫跟随真实焦点宿主，光标在数字框内即可滚轮步进。

```java
AstInputNumber qty = new AstInputNumber(1, 999, 1, 1);
boolean requested = qty.requestFocusInWindow();   // 焦点直达内层文本框
```

## InputNumber 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| min | 最小值（构造时设定，min &gt; max 抛 IAE） | double | — | 构造参数 |
| max | 最大值（构造时设定） | double | — | 构造参数 |
| step | 步进值（构造时设定，须 &gt; 0） | double | &gt; 0 | 构造参数 |
| precision | 小数位数（构造时设定） | int | 0 - 6 | 0（int 重载） |
| value | 当前值（始终在 [min, max] 内，按精度归一） | double | [min, max] | clamp(initial) |
| disabled | 禁用状态 | boolean | — | false |

## InputNumber 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstInputNumber | 构造数字输入框（整数精度） | double min, double max, double step, int initial | 构造器 |
| AstInputNumber | 构造数字输入框，指定小数精度 | double min, double max, double step, double initial, int precision | 构造器 |
| getValue | 获取当前数值 | — | double |
| setValue | 设置数值（按精度归一并钳制，触发监听器） | double v | void |
| addValueListener / removeValueListener | 注册 / 注销值变化监听（A5 弱引用多播，注册序触发；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） | Consumer&lt;Double&gt; l | void |
| setValueListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addValueListener / removeValueListener | Consumer&lt;Double&gt; l | void |
| setDisabled / setEnabled | 禁用 / 启用（联动文本框与步进按钮） | boolean d / boolean enabled | void |
| setSize | 尺寸档位（int 或 SizeTier 枚举，越界抛 IAE） | int t 或 SizeTier tier | void |
| getFormValue | 表单取值（整数返回干净整数串） | — | String |
| setFormValue | 表单值写回（解析失败设为 0） | String v | void |
| setInvalid | 校验失败红框开关 | boolean inv | void |
| requestFocusInWindow / requestFocus / isFocusOwner / hasFocus | 焦点五件套转发内层文本组件（A1）；外层非 Tab 停靠点；点击装饰区即进入输入 | — / boolean temporary（requestFocus 重载） | boolean（`requestFocus()` 为 void） |


## 高级交互（2026-10-23）

- **滚轮**：聚焦时上滚+step/下滚-step（`setWheelEnabled(false)` 关闭；未聚焦不响应）。
