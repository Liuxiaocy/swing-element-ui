# Form 表单

标签 + 输入组件 + 校验规则三段式表单：`AstForm` 为容器（继承
`AstContainerComponent`），每个字段一行（标签、输入区、错误提示行），校验失败时
错误行展开 + 整行抖动动画。校验入口为 `validateForm()`（JPanel 继承的
`Container.validate()` 已被占用，故方法名带 Form 后缀）。配套两个可选实现接口：
`FormValueProvider`（取值/回填契约，AstInput/AstSelect/AstCascader 等自绘组件已实现）
与 `FormInvalidMarker`（错误红框标记，AstInput/AstCascader 已实现）。线程口径：所有
公开方法仅 EDT。

## 快速开始

```java
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstForm;

AstForm form = new AstForm();
form.setLabelWidth(80);                          // 标签固定宽（仅左置标签生效）
form.addField("姓名", new JTextField("", 16), new AstForm.RequiredRule());
form.addField("邮箱", new JTextField("", 16),
        new AstForm.RequiredRule(), new AstForm.EmailRule());
form.addField("手机号", new JTextField("", 16),
        new AstForm.RequiredRule(), new AstForm.PhoneRule());
form.setActions(new AstButton("提交", AstButton.PRIMARY, false),
        new AstButton("重置", AstButton.DEFAULT, false));

if (form.validateForm()) {
    // 全部规则通过：在此取值落库
} else {
    int errorCount = form.getErrors().size();    // 标签 → 该字段首条错误文案
}

JFrame frame = new JFrame("入厂登记");
frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
frame.getContentPane().add(new JScrollPane(form));
frame.setSize(480, 320);
frame.setVisible(true);
```

## 内置校验规则

规则实现 `AstForm.ValidationRule` 接口：`validate(value, fieldLabel)` 返回 null 表示
通过，返回非 null 字符串为错误文案。`addField` 的可变参规则**按声明顺序执行、
遇到第一个失败即停**——有依赖的规则先者在前（如 `TypeRule` 在 `RangeRule` 之前）。
除 `RegexRule` 族外，空值（null/纯空白）一律视为通过——必填语义由 `RequiredRule`
显式表达。

| 规则 | 说明 |
|---|---|
| `RequiredRule` | 必填：值不能为 null、空串或纯空白 |
| `MinLengthRule(int min)` | 最小长度（null 值按必填口径报错） |
| `MaxLengthRule(int max)` | 最大长度 |
| `RegexRule(String regex, String message)` | 正则匹配（空值跳过，由 RequiredRule 负责） |
| `EmailRule` | 邮箱格式（`xxx@xxx.xxx`） |
| `PhoneRule` | 中国大陆手机号（1 开头 11 位数字） |
| `TypeRule(Kind)` | 类型校验：`Kind.NUMBER` 数字 / `Kind.DATE` 日期（ISO `yyyy-MM-dd`）；空值跳过 |
| `RangeRule(double min, double max)` | 数值范围 [min, max] 双侧含边界；非数值串沿用 TypeRule.NUMBER 口径报「必须是数字」；min > max 构造抛 IAE |
| `DateRangeRule(LocalDate min, LocalDate max)` | 日期范围：不早于 min、不晚于 max（双侧含边界；null 边界跳过该侧，双侧均 null 或 min 晚于 max 构造抛 IAE）；非 `yyyy-MM-dd` 串沿用 TypeRule.DATE 口径 |

```java
import javax.swing.JTextField;
import org.swelement.ui.AstForm;

AstForm form = new AstForm();
form.addField("数量", new JTextField("", 12),
        new AstForm.TypeRule(AstForm.TypeRule.Kind.NUMBER),   // 先判数字（RangeRule 复用其口径）
        new AstForm.RangeRule(1, 100));                       // 数值范围 [1, 100]（含边界）
form.addField("工号", new JTextField("", 12),
        new AstForm.MinLengthRule(6),
        new AstForm.RegexRule("^GH\\d{6}$", "工号须为 GH 开头 6 位数字"));
form.addField("备注", new JTextField("", 12), new AstForm.MaxLengthRule(200));
```

范围规则典型组合：

```java
import java.time.LocalDate;
import javax.swing.JTextField;
import org.swelement.ui.AstForm;

AstForm form = new AstForm();
form.addField("生效日", new JTextField("", 12),
        new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE),
        new AstForm.DateRangeRule(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
form.addField("复审日", new JTextField("", 12),
        new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE),
        new AstForm.DateRangeRule(LocalDate.of(2026, 1, 1), null));   // 只设下界
```

## 跨字段校验（CrossFieldRule / ContextualRule）

比较两个字段的规则走**三参机制**：包级接口 `ContextualRule extends ValidationRule`
声明 `validate(value, fieldLabel, valueOfLabel)`，第三参为「按标签取另一字段当前值」
的查找函数，由 `AstForm` 校验入口注入（重名标签取首个添加的字段，无该标签返回
null）。其二参签名 default 实现返回 null（跳过不误报）——仅在表单外直接调用时兜底。
业务侧开箱即用 `CrossFieldRule`（内置两种比较）；需要自定义跨字段逻辑须在
`org.swelement.ui` 包内实现 `ContextualRule`。

- `CrossFieldRule.dateAfter(otherLabel)`——本字段日期须**严格晚于**对侧（等于也失败）；
  两侧任一为空或非 `yyyy-MM-dd` 时跳过（必填与格式归 `RequiredRule`/`TypeRule.DATE`）；
- `CrossFieldRule.equalsField(otherLabel)`——本字段值须与对侧相等（null 视同空串）；
  对侧标签不存在按空串处理——本字段非空即报「不一致」，标签笔误尽早暴露；
- 两个工厂对 null/空串标签抛 IAE。

```java
import javax.swing.JTextField;
import org.swelement.ui.AstForm;

AstForm form = new AstForm();
form.addField("开始日期", new JTextField("", 12),
        new AstForm.RequiredRule(), new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE));
form.addField("结束日期", new JTextField("", 12),
        new AstForm.RequiredRule(), new AstForm.TypeRule(AstForm.TypeRule.Kind.DATE),
        AstForm.CrossFieldRule.dateAfter("开始日期"));        // 须严格晚于开始日期
form.addField("密码", new JTextField("", 12), new AstForm.RequiredRule());
form.addField("确认密码", new JTextField("", 12),
        new AstForm.RequiredRule(),
        AstForm.CrossFieldRule.equalsField("密码"));          // 两次输入须一致
```

## 实时校验时机（touched 语义）

AntD Form 对齐——**未触碰的字段不主动报错**：

- **失焦校验**：字段获焦时记录值基线；失焦时值较基线变化（或字段已标错）才执行
  全规则单字段校验。单纯点进又点出（值未变）不报错；
- **变更复检撤错**：已标错字段的文本变更（DocumentListener）或复选/开关类变更
  （ItemListener）即时复检——错误一旦出现，修复输入立刻消除；未标错字段不因变更
  主动报错；
- 监听器**递归装到输入组件子树**——AstInput 等容器组件的内嵌原生文本框才是
  焦点/文档事件的实际源；`validateForm()` 与实时校验共用同一单字段口径。

## 取值：FormValueProvider 与注册表

字段取值按三级顺序解析（`addField` 取初值与校验取值同口径）：

1. **`FormValueProvider` 实现**（最优先）——AstInput / AstSelect / AstInputNumber /
   AstDatePicker / AstCascader 等自绘组件；
2. **注册表**——`AstForm.registerValueExtractor(Class, Function<JComponent,String>)`
   静态全局注册（进程级生效、线程安全、重复注册覆盖、可覆盖内建取值）。匹配为
   **精确类**：仅 `input.getClass()` 与注册类型相等才命中，不沿父类/接口回退
   （需要族级取值请逐类注册）；
3. **内建**——`JTextField` / `JTextArea`（getText）与 `JComboBox`（选中项 toString，
   空选为空串）。

全部未命中时抛 `IllegalArgumentException`（静默返回空串的旧行为已废止），消息附组件
类名与注册指引；`addField` 在取初值时即刻暴露，配置笔误不会潜伏到第一次校验。

```java
import javax.swing.JSlider;
import org.swelement.ui.AstForm;

// ① 注册表：为未实现 FormValueProvider 的组件按精确类注册取值函数
AstForm.registerValueExtractor(JSlider.class,
        c -> String.valueOf(((JSlider) c).getValue()));   // 滑块值 → "0".."100"

// ② 未注册的未知组件：addField 取初值时即抛 IAE（消息附类名与注册指引）
AstForm form = new AstForm();
try {
    form.addField("附件", new javax.swing.JLabel("静态文字"));
} catch (IllegalArgumentException e) {
    // "no value extractor registered for javax.swing.JLabel — register via
    //  AstForm.registerValueExtractor(...) or implement FormValueProvider"
}
```

## 错误展示与聚合

- **视觉**：必填字段标签前显示 `*` 星号（dangerText 深化色，浅/暗主题均达文字 AA）；
  校验失败时字段下方错误行展开（20px 高，dangerText 红字，随进度淡入）+ 整行抖动；
  实现 `FormInvalidMarker` 的自绘组件显示红框，原生 `JTextField` 直接换 1px danger
  边框（清除时恢复默认边框）；
- **聚合口径**：`getErrors()` 返回「字段标签 → 该字段首条错误文案」的有序映射
  （防御性拷贝，按字段添加序）；**重名 label 的错误按字段身份存储、互不覆盖**
  （内部 IdentityHashMap），聚合时同标签保留先出现字段的那条；跨字段规则按标签
  取值同取首个字段；
- `clearAllErrors()` 清错误状态与红字（不动值）；`reset()` 清错误并将字段值恢复到
  `addField` 时的初始值（仅 `FormValueProvider` 与 `JTextField` 支持回填）。

```java
import javax.swing.JTextField;
import org.swelement.ui.AstForm;
import java.util.Map;

AstForm form = new AstForm();
form.addField("姓名", new JTextField("", 12), new AstForm.RequiredRule());

form.validateForm();                               // false：姓名为空
Map<String, String> errors = form.getErrors();     // {"姓名": "姓名不能为空"}
form.clearAllErrors();                             // 清错误状态与红字（不动值）
form.reset();                                      // 清错误 + 字段值恢复初始值
```

## 标签位置 · 布局 · 尺寸

- **标签位置**：`setLabelPosition`——`POS_LEFT`（左置，默认，标签带「：」后缀）/
  `POS_TOP`（上置）/ `POS_RIGHT`（右置）；越界抛 IAE；
- **标签宽度**：`setLabelWidth(int)` 固定宽（仅左置生效，负数 IAE）；
  `setLabelWidthAuto()` 按最宽标签（含必填星号）自适应——之后调用 `setLabelWidth`
  会关闭自适应；
- **多列**：`setColumns(1..4)`（默认 1，越界 IAE），字段行优先填充，列距 16 / 行距 32；
- **尺寸档位**：`setSize(tier)`（`SIZE_LARGE`/`SIZE_DEFAULT`/`SIZE_SMALL`，或类型安全的
  `setSize(SizeTier)`）——反射下发到每个字段组件的 `setSize(int)`（AstInput/AstSelect
  等已实现），不支持的组件（如原生 JTextField）静默跳过；**之后新增的字段自动套用
  当前档位**；左置标签单元格高度随档位（40/32/28）；
- **按钮区**：`setActions(Component...)` 左对齐按钮行（按钮间 8px，与字段区间距
  48px；空数组或含 null 抛 IAE）。

```java
import javax.swing.JTextField;
import org.swelement.ui.AstForm;

AstForm form = new AstForm();
form.setLabelPosition(AstForm.POS_TOP);    // 标签上置（POS_LEFT 左置默认 / POS_RIGHT 右置）
form.setColumns(2);                        // 双列（1..4，行优先填充）
form.addField("批次号", new JTextField("", 14), new AstForm.RequiredRule());
form.addField("产品", new JTextField("", 14));
form.setLabelWidthAuto();                  // 按最宽标签自适应（左置模式）
```

## 方法总表

AstForm 公开成员全列（1 构造器 + 15 方法 + 1 静态注册口）。

### 构造与字段

| 方法 | 说明 |
|---|---|
| `AstForm()` | 创建表单（字段区默认单列，背景透明） |
| `addField(String, JComponent, ValidationRule...)` | 添加字段（标签/组件 null 抛 IAE；规则按序执行遇首个失败即停；新字段自动套当前档位；未知取值类型取初值时抛 IAE） |
| `validateForm()` | 校验全部字段（先清空既有错误；返回 true = 全部通过） |
| `getErrors()` | 当前错误聚合：标签 → 首条错误（防御性拷贝、按字段添加序、重名保留先出现字段） |
| `clearAllErrors()` | 清全部错误状态与红字（不动字段值） |
| `reset()` | 清错误 + 字段值恢复初始值（FormValueProvider/JTextField 支持回填） |

### 标签与布局

| 方法 | 说明 |
|---|---|
| `setLabelPosition(int)` | 标签位置（POS_LEFT/POS_TOP/POS_RIGHT；越界抛 IAE） |
| `setLabelWidth(int)` | 标签固定宽（仅 POS_LEFT 生效；负数抛 IAE；关闭自适应） |
| `setLabelWidthAuto()` | 标签宽按最宽标签（含必填星号）自适应 |
| `setColumns(int)` / `getColumns()` | 字段区列数（1..4，默认 1；越界抛 IAE） |
| `setActions(Component...)` | 按钮区（左对齐、按钮间 8px、与字段区间距 48px；空/含 null 抛 IAE） |
| `getPreferredSize()` | 首选尺寸（非空表单补回一档尾随行距；设按钮区时不补） |

### 尺寸档位

| 方法 | 说明 |
|---|---|
| `setSize(int)` | 档位（SIZE_LARGE/SIZE_DEFAULT/SIZE_SMALL；越界抛 IAE；反射下发字段组件，不支持的静默跳过） |
| `setSize(SizeTier)` | 类型安全档位入口（序数与 int 一致；null 抛 NPE） |
| `getSizeTier()` | 当前档位 |

### 取值注册（静态）

| 方法 | 说明 |
|---|---|
| `registerValueExtractor(Class<? extends JComponent>, Function<JComponent,String>)` | 注册自定义组件取值函数（静态全局、精确类匹配、可覆盖内建、重复注册覆盖；type/extractor 为 null 抛 IAE） |

常量与嵌套类型：`POS_LEFT=0 / POS_TOP=1 / POS_RIGHT=2`、
`SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2`；规则族 `ValidationRule`（接口）、
`RequiredRule`、`MinLengthRule`、`MaxLengthRule`、`RegexRule`、`EmailRule`、`PhoneRule`、
`TypeRule`（含 `Kind {NUMBER, DATE}`）、`RangeRule`、`DateRangeRule`、
`CrossFieldRule`（`dateAfter`/`equalsField` 静态工厂）；`ContextualRule` 为包级接口
（自定义实现须在 `org.swelement.ui` 包内）。配套契约接口 `FormValueProvider`
（getFormValue/setFormValue）与 `FormInvalidMarker`（setInvalid）。

## 相关组件

- [DynamicForm](dynamicform.md)——JSON 驱动的动态表单，继承 AstForm 复用全部校验规则；
- [Cascader](cascader.md) / [Select](select.md) / [Input](input.md)——已实现
  FormValueProvider 的字段组件，可直接 addField；
- 校验文案已 i18n（zh/en 资源包，切换 Locale 后**新构造的规则实例**带新语言文案）。

## V1 边界

- 规则输入为**字符串口径**（取值函数返回 String）：数值/日期规则各自解析，日期统一
  ISO `yyyy-MM-dd`；
- 自定义跨字段规则须在 `org.swelement.ui` 包内实现 `ContextualRule`（业务包不可见）；
- 实时校验依赖真实焦点/文档事件：未加入窗口的组件不投递 FOCUS 事件（自检亦经
  内部判定路径驱动）；
- `reset()` 仅回填 FormValueProvider/JTextField 两类字段（JTextArea/JComboBox 不回填）；
- 无「滚动到错误字段」、无错误汇总面板、无按字段禁用跳过校验的 API；
- `registerValueExtractor` 精确类匹配：注册父类不覆盖子类实例的查找（逐类注册）。

自检：`java -ea -cp out org.swelement.ui.AstForm`
