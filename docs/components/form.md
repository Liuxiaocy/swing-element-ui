# Form 表单

标签 + 输入组件 + 校验规则三段式表单容器：每个字段一行，校验失败时错误行展开并整行抖动，必填字段标签前显示红色星号。

## 基本用法

添加字段、绑定校验规则并提交校验。

```java
import org.swelement.ui.*;
import javax.swing.*;

AstForm form = new AstForm();
form.addField("姓名", new JTextField("", 16), new AstForm.RequiredRule());
form.addField("邮箱", new JTextField("", 16),
        new AstForm.RequiredRule(), new AstForm.EmailRule());
form.setActions(new AstButton("提交", AstButton.PRIMARY, false),
        new AstButton("重置", AstButton.DEFAULT, false));
boolean ok = form.validateForm();                          // 存在校验失败的字段时为 false
java.util.Map<String, String> errors = form.getErrors();   // 标签 → 首条错误文案
form.reset();                                              // 清错误并把字段值恢复到初始值
```

## 内置校验规则

规则按 `addField` 声明顺序执行，遇到第一个失败即停止；除 RegexRule 族外空值一律视为通过，必填语义由 `RequiredRule` 显式表达。内置规则：`RequiredRule`（必填）、`MinLengthRule(int)` / `MaxLengthRule(int)`（长度）、`RegexRule(String, String)`（正则）、`EmailRule`（邮箱）、`PhoneRule`（手机号）、`TypeRule(Kind)`（`Kind.NUMBER` 数字 / `Kind.DATE` 日期，ISO `yyyy-MM-dd`）、`RangeRule(double, double)`（数值范围，双侧含边界）、`DateRangeRule(LocalDate, LocalDate)`（日期范围，null 边界跳过该侧）。

```java
AstForm form = new AstForm();
form.addField("数量", new JTextField("", 12),
        new AstForm.TypeRule(AstForm.TypeRule.Kind.NUMBER),   // 先判数字
        new AstForm.RangeRule(1, 100));                       // 再判 [1, 100]（含边界）
form.addField("生效日", new JTextField("", 12),
        new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE),
        new AstForm.DateRangeRule(java.time.LocalDate.of(2026, 1, 1), null));  // 只设下界
```

## 跨字段校验

`CrossFieldRule` 比较两个字段：`dateAfter(label)` 要求本字段日期严格晚于对侧（等于也失败；两侧任一为空或非 `yyyy-MM-dd` 时跳过）；`equalsField(label)` 要求两字段值一致。对侧字段变更后会联动复检引用方，跨字段错误即时清除或浮现。

```java
AstForm form = new AstForm();
form.addField("开始日期", new JTextField("", 12),
        new AstForm.RequiredRule(), new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE));
form.addField("结束日期", new JTextField("", 12),
        new AstForm.RequiredRule(), new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE),
        AstForm.CrossFieldRule.dateAfter("开始日期"));       // 须严格晚于开始日期
form.addField("密码", new JTextField("", 12), new AstForm.RequiredRule());
form.addField("确认密码", new JTextField("", 12),
        new AstForm.RequiredRule(), AstForm.CrossFieldRule.equalsField("密码"));
```

## 标签与布局

标签支持左置（默认，可设固定宽或按最宽标签自适应）、上置、右置；字段区支持 1-4 列（行优先填充，列距 16 / 行距 32）。校验时机为 touched 语义：未触碰的字段不主动报错，已标错字段变更输入即时复检撤错；字段失焦且值较获焦基线变化时触发单字段校验。

```java
AstForm form = new AstForm();
form.setLabelPosition(AstForm.POS_TOP);   // POS_LEFT / POS_TOP / POS_RIGHT
form.setColumns(2);                       // 双列（1..4）
form.addField("批次号", new JTextField("", 14), new AstForm.RequiredRule());
form.addField("产品", new JTextField("", 14));
form.setLabelWidthAuto();                 // 按最宽标签自适应（仅左置生效）
form.setSize(AstForm.SIZE_SMALL);         // 档位下发给支持的字段组件
```

自定义组件取值：实现 `FormValueProvider`（AstInput / AstSelect / AstCascader / AstInputNumber 等已实现），或静态注册 `AstForm.registerValueExtractor(Class, Function)`（精确类匹配，可覆盖 JTextField / JTextArea / JComboBox 的内建取值）；全部未命中时 `addField` 在取初值时抛 `IllegalArgumentException`。

## Form 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| labelPosition | 标签位置 | int | POS_LEFT / POS_TOP / POS_RIGHT | POS_LEFT |
| labelWidth | 标签固定宽度（px，仅左置生效） | int | ≥ 0 | 100 |
| columns | 字段区列数 | int | 1 - 4 | 1 |
| sizeTier | 尺寸档位（下发给字段组件） | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## 异步校验

慢速/远程校验（用户名查重、唯一性检查）用 `AsyncRule`：同步规则先行，通过后 Checker 在后台线程执行，结果回 EDT 置错——错误展示与同步规则同一位置。

```java
AstForm form = new AstForm();
AstInput username = new AstInput("用户名");
form.addField("用户名", username, new AstForm.RequiredRule(),
        new AstForm.AsyncRule(new AstForm.AsyncRule.Checker() {
            public String check(String value, String fieldLabel) {
                // 后台线程执行——不得触碰 Swing 组件；返回 null 通过、字符串为错误
                return "admin".equals(value) ? "用户名已被占用" : null;
            }
        }));
// 同步 + 异步整体校验：onDone 恒在 EDT 回调
form.validateFormAsync(new java.util.function.Consumer<Boolean>() {
    public void accept(Boolean ok) { /* true = 全部通过（含后台） */ }
});
```

Checker 抛异常按「后台校验执行异常」置错（不裸抛）；同步规则失败时短路（后台不执行）。

## Form 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstForm | 创建表单（默认单列，背景透明） | — | 构造器 |
| addField | 添加字段（规则按序执行；未知取值类型抛 IAE） | String label, JComponent input, ValidationRule... rules | void |
| validateForm | 校验全部字段（先清空既有错误） | — | boolean |
| getErrors | 当前错误聚合（标签 → 首条错误，按字段添加序） | — | Map&lt;String, String&gt; |
| clearAllErrors | 清除全部错误状态与红框（不动字段值） | — | void |
| reset | 清错误并将字段值恢复到初始值 | — | void |
| setActions | 设置左对齐按钮区（空数组或含 null 抛 IAE） | Component... buttons | void |
| setLabelPosition | 设置标签位置（越界抛 IAE） | int p | void |
| setLabelWidth / setLabelWidthAuto | 标签固定宽（负数抛 IAE）/ 按最宽标签自适应 | int w / — | void |
| setColumns / getColumns | 字段区列数（越界抛 IAE） | int columns / — | void / int |
| setSize / getSizeTier | 尺寸档位（int 或 SizeTier 枚举，越界抛 IAE） | int tier 或 SizeTier tier / — | void / int |
| registerValueExtractor | 静态注册自定义组件取值函数（精确类匹配，重复注册覆盖） | Class&lt;? extends JComponent&gt;, Function&lt;JComponent, String&gt; | void |
