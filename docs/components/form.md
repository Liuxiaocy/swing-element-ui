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

## 部分校验与子集校验双通道（W9）

只校部分字段有两条通道，**选择指引**：

- **`validateField(String... labels)`（AstForm，W9——范围隔离）**：只评估显式圈定的字段。范围外字段的错误**不写入**（错误行 / 红框 / `getErrors()` 聚合均不出现），范围外字段的**既有**错误也保持不动（「不写入」而非「校验后清除」）；部分校验不外溢依赖方（联动复检不在此通道）。单页表单「先校这一格」、字段全部可见、要求「校谁谁红、其余不动」的精准范围校验用它。
- **`validateFields(Collection<String> labels)`（AstDynamicForm，V2-4——全量连带）**：复用全量 `validateForm()` 机制执行——子集外字段的连带错误行也会被点亮（对分步表单消费方不可见：非当前步字段行已隐藏），分步推进路径在判定通过后须经 `clearAllErrors()` 净场（AstFormDialog「下一步」即此模式）。

**分步表单场景选择句**：字段行按步隐藏（FieldSpec.step / AstFormDialog 分步）且推进后愿意整表净场的，用 `validateFields`（全量连带，白得隐藏步错误的把关）；字段全部可见、只需精准子集错误面的，用 `validateField`（范围隔离，范围外一动不动）。

```java
AstForm form = new AstForm();
form.addField("工号", new JTextField("", 12), new AstForm.RequiredRule());
form.addField("手机号", new JTextField("", 12),
        new AstForm.RequiredRule(), new AstForm.PhoneRule());
// 只校手机号：工号留空也不亮错（范围外错误不写入；既有错误保持不动）
boolean phoneOk = form.validateField("手机号");
```

口径细节：范围按 label 等值匹配全部命中字段（重名 label 全部入范围）；未知 label 与 null 元素宽容跳过不抛；空 labels（或 null 数组）无字段须校验恒过。

## 运行时字段面与服务端错误（W9）

字段可在运行时增删；服务端校验失败经 `setFieldError` 注入——与规则错误**同一显示通道**（错误行展开 + 抖动 + 红框，`getErrors()` 即含该消息）。注入后用户编辑该字段触发既有复检通道：编辑后规则通过则服务端错误随之消除（与规则错误同生命周期），无需额外清理。

```java
AstForm form = new AstForm();
AstInput emp = new AstInput("如 W1024");
form.addField("工号", emp, new AstForm.RequiredRule());
form.removeField("工号");     // 移除单字段：fields/布局行/错误态三面同步摘除（未命中 no-op 不抛）
form.addField("工号", emp, new AstForm.RequiredRule());   // 重新添加（同规格）
form.setFieldError("工号", "工号已存在");   // 服务端错误注入（null = 清除该字段错误；未知字段抛 IAE）
form.scrollToField("工号");   // 滚动字段行进可视区（不在滚动容器内时 no-op）
form.focusField("工号");      // 聚焦字段（provider 件直达内层可聚焦件；须在已显示窗口内，焦点异步到达）
form.clearFields();           // 移除全部字段（getValues 为空 Map、validateForm 恒过；按钮区不动）
```

**removeField 跨字段依赖连带提示**：移除字段不会摘除其它字段规则里指向它的 `CrossFieldRule`——被移除侧按标签取值为 null，`equalsField` 按**对侧空串**语义比较（null 视同 ""）：本字段值非空即判不等报错；`dateAfter` 两侧任一为空跳过、不受影响。移除跨字段依赖的对侧字段时，请一并清空或移除引用方字段（或改走 `AstDynamicForm.removeFieldSpec` + `rebuild` 整组重建）。

## 批量取值与回填（W9）

`getValues()` / `setValues(Map)` 按字段标签批量往返（v-model 对应）。值面收口在 `FormValueProvider`：**非 provider 字段（裸 JTextField / JTextArea / JComboBox 及仅注册 extractor 的类型）不进 Map**，读写双面同口径（「读得进而写不回」的非对称面比显式跳过更危险）；返回保持字段添加顺序的有序 Map，重名 label 取先登记者；`setValues` 未命中 label 忽略（宽容口径），value 为 null 按各组件 setFormValue 的宽容契约处理（如 TimePicker 复位构造初值）。

```java
AstForm form = new AstForm();
AstTimePicker start = new AstTimePicker(true);
start.setTime(9, 30, 15);              // 无空态：不设值时取构造初值 "00:00:00"
form.addField("点检时间", start);
AstTriStateCheckBox done = new AstTriStateCheckBox();
form.addField("全检完成", done);
java.util.Map<String, String> values = form.getValues();
// {"点检时间"="09:30:15", "全检完成"="false"}——机器格式见各组件「表单集成」节
java.util.Map<String, String> fill = new java.util.LinkedHashMap<String, String>();
fill.put("点检时间", "14:05");       // 秒缺省为 0 → 含秒构造回读 "14:05:00"
fill.put("全检完成", "null");        // 三态串：半选
form.setValues(fill);                // 批量回填（未命中 label 忽略）
```

## 字段规则整体替换与值变化监听（W13-T1）

`setFieldRules(label, rules...)` 以给定规则数组**整体替换**该字段在 `addField` 时登记的规则（非追加——旧规则自此全部退场），后续 `validateForm()`/`validateField(...)`/失焦与变更复检均按新规则判定；替换时同步清除该字段既有错误态（错误行收起/红框撤除/`getErrors()` 聚合项消失——旧规则产生的错误在新规则下语义不明，服务端注入错误一并清除）。label 未命中（含 null）抛 IAE；rules 为 null 与 `addField` 同宽容口径（视为空规则数组）；必填星号按 `addField` 时的规则渲染，本方法不重渲。

`addFieldChangeListener(BiConsumer<String, String>)` 注册字段值变更监听：任一**已适配 provider 字段件**值变化时回调 `(label, 新值)`——新值与 `getValues()` 值面同源。适配器在 `addField` 时按字段件类型自动挂载（键入与程序赋值均触发）。**适配表（7 类）**：AstInput / AstTextArea / AstAutoComplete（内嵌 AstInput 通道）→ 全文文本；AstSwitch / AstCheckbox → `"true"/"false"`；AstTriStateCheckBox → `"true"/"false"/"null"`；AstRate → 数字串。**不触发（口径写死）**：非 provider 裸件（JTextField/JComboBox 等）与其余 provider 件（AstSelect/AstInputNumber/AstDatePicker/AstCascader/AstTimePicker/AstFloatField/AstColorPicker/AstTreeSelect/AstUpload）——后续批次按各件既有监听口扩充。监听器由组件强引用持有（匿名实例可直接传入）；单监听器异常隔离留痕（不影响其余监听器）；重名 label 各行独立触发；`reset()` 经 setFormValue 回填初值同样视为值变化。

```java
import org.swelement.ui.AstForm;
import org.swelement.ui.AstInput;

AstForm form = new AstForm();
AstInput lot = new AstInput("如 W1024");
form.addField("批次号", lot, new AstForm.MaxLengthRule(8));

java.util.function.BiConsumer<String, String> onFieldChange =
        (label, value) -> { /* label=字段标签；value=新值（与 getValues() 值面同源） */ };   // 监听器由组件强引用持有
form.addFieldChangeListener(onFieldChange);   // 已适配字段（AstInput 等）键入/程序赋值均回调

// 整体替换：MaxLengthRule(8) → 必填 + 工号正则（旧规则全部退场，既有错误态同步清除）
form.setFieldRules("批次号", new AstForm.RequiredRule(),
        new AstForm.RegexRule("^W\\d{4}$", "工号格式不正确"));
form.setFieldRules("批次号", new AstForm.MaxLengthRule(8));   // 换回（同样整体替换语义）
```

`AstDynamicForm` 继承同口径：`build()` / `rebuild()` 展开的字段同样按类型挂适配器（见 [dynamicform.md](dynamicform.md)）。

## Form 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstForm | 创建表单（默认单列，背景透明） | — | 构造器 |
| addField | 添加字段（规则按序执行；未知取值类型抛 IAE） | String label, JComponent input, ValidationRule... rules | void |
| setFieldRules | 字段校验规则**整体替换**（W13-T1：旧规则全部退场、既有错误态同步清除〔含服务端注入错误〕；label 未命中抛 IAE；rules null 视为空数组；必填星号不重渲） | String label, ValidationRule... rules | void |
| addFieldChangeListener | 字段值变更监听（W13-T1：适配表内 7 类字段变化回调 (label, 新值)，与 getValues 值面同源；监听器由组件强引用持有，匿名实例可直接传入；单监听器异常隔离；裸件/未适配件不触发） | BiConsumer&lt;String, String&gt; listener | void |
| validateForm | 校验全部字段（先清空既有错误） | — | boolean |
| getErrors | 当前错误聚合（标签 → 首条错误，按字段添加序） | — | Map&lt;String, String&gt; |
| clearAllErrors | 清除全部错误状态与红框（不动字段值） | — | void |
| reset | 清错误并将字段值恢复到初始值 | — | void |
| setActions | 设置左对齐按钮区（空数组或含 null 抛 IAE） | Component... buttons | void |
| setLabelPosition | 设置标签位置（越界抛 IAE） | int p | void |
| setLabelWidth / setLabelWidthAuto | 标签固定宽（负数抛 IAE）/ 按最宽标签自适应 | int w / — | void |
| setColumns / getColumns | 字段区列数（越界抛 IAE） | int columns / — | void / int |
| setSize / getSizeTier | 尺寸档位（int 或 SizeTier 枚举，越界抛 IAE） | int tier 或 SizeTier tier / — | void / int |
| validateField | 部分字段校验（W9 范围隔离：范围外错误不写入、既有错误保持不动；未知 label 宽容跳过；空 labels 恒过；不外溢依赖方） | String... labels | boolean |
| removeField / clearFields | 运行时移除单字段（fields/布局行/错误态三面同步；未命中 no-op）/ 移除全部字段（W9） | String label / — | void |
| setFieldError | 注入/清除服务端错误（走规则错误显示通道；编辑复检通过即消除；null 清除；未知字段抛 IAE） | String label, String message | void |
| focusField / scrollToField | 校验失败定位：聚焦字段（provider 件直达内层；须在已显示窗口内）/ 滚动字段行进可视区（无滚动容器 no-op）；未知 label / null 抛 IAE | String label | void |
| getValues / setValues | 批量取值/回填（W9，v-model 对应；仅 FormValueProvider 字段，读写同口径；有序 Map、重名取先登记；setValues 未命中忽略、null Map 抛 IAE） | — / Map&lt;String, String&gt; | Map&lt;String, String&gt; / void |
| registerValueExtractor | 静态注册自定义组件取值函数（精确类匹配，重复注册覆盖） | Class&lt;? extends JComponent&gt;, Function&lt;JComponent, String&gt; | void |
