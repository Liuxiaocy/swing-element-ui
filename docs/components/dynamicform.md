# DynamicForm 动态表单

阶段三收尾新增：`AstDynamicForm` 继承 Form 表单（`AstForm`，见
组件索引 §7.15），用 **FieldSpec 声明式字段规格**描述表单，
`build()` 时一次性展开为 `addField` 调用——MES「specs JSON 驱动录入」的落地
基础（JSON 解析不做：业务侧供 spec 列表，保持零依赖）。

```java
import org.swelement.ui.AstDynamicForm;

AstDynamicForm form = new AstDynamicForm();
form.addFieldSpec(new AstDynamicForm.FieldSpec("姓名", AstDynamicForm.InputType.TEXT).required(true));
form.addFieldSpec(new AstDynamicForm.FieldSpec("年龄", AstDynamicForm.InputType.NUMBER).defaultValue("30"));
form.addFieldSpec(new AstDynamicForm.FieldSpec("入职日期", AstDynamicForm.InputType.DATE).defaultValue("2026-01-15"));
form.addFieldSpec(new AstDynamicForm.FieldSpec("部门", AstDynamicForm.InputType.SELECT)
        .options("生产部", "质检部", "仓储部").defaultValue("质检部"));
form.addFieldSpec(new AstDynamicForm.FieldSpec("同意协议", AstDynamicForm.InputType.CHECKBOX)
        .required(true).defaultValue("false"));
form.addFieldSpec(new AstDynamicForm.FieldSpec("工号", AstDynamicForm.InputType.TEXT).regex("^W\\d{6}$"));
form.build();                        // 构建期一次性展开（二次调用抛 IllegalArgumentException）
if (form.validateForm()) {           // 校验完全复用 AstForm.validateForm
    // 提交
}
```

## 展开规则

| InputType | 字段组件 | 内建规则 |
|---|---|---|
| TEXT | AstInput | — |
| NUMBER | AstInputNumber（范围 [-1e12, 1e12]，步进 1） | TypeRule（NUMBER） |
| DATE | AstDatePicker（单值模式） | TypeRule（DATE，yyyy-MM-dd） |
| SELECT | AstSelect（单选、不可筛选，标签即值） | — |
| CHECKBOX | AstCheckbox（表单值 "true"/"false"） | — |
| TEXTAREA | AstTextArea（多行文本，表单值 = 全文含换行） | — |
| SWITCH | AstSwitch（表单值 "true"/"false"） | — |
| RATE | AstRate（默认 5 星不允许半星；表单值数字串 "0".."5"，setFormValue 越界钳制并按步进对齐） | — |
| UPLOAD | AstUpload（表单值 = 已入队文件名分号连接；defaultValue 作预置文件名） | — |

规格附加：`required` → RequiredRule（CHECKBOX/SWITCH 为**必勾**规则，"false"
不通过）；`regex` → RegexRule（错误文案 = 标签 + " 格式不正确"）；`defaultValue`
→ 构建时写入组件初始值（NUMBER 须可解析数值、DATE 须 yyyy-MM-dd、
CHECKBOX/SWITCH 须 true/false、RATE 须可解析数值（越界钳制 [0,5]、步进对齐）、
TEXT/TEXTAREA/UPLOAD 任意串，违反即 IllegalArgumentException 且消息附值）。

## UPLOAD 字段（装配与摘要行）

UPLOAD 规格展开为**装配单元格**：AstUpload 本体 + 字段下方**队列摘要行**
（错误行同位槽位）——随队列刷新「N 个文件」/「N 个文件，M 个失败」
（M>0 时 dangerText 色；空队列不渲染、不占位；文案 i18n 键
`form.field.upload-summary` / `form.field.upload-failed`）。

- **分号口径**：表单值 = 已入队文件名分号连接；`defaultValue` 作**预置文件名**
  （addFiles 须真实文件，预置名仅记录用于表单回显，不产生队列条目）。文件名
  本身含分号时分号串切分有损——逐名消费改用 `AstUpload.getFileNames()`
  （见 [upload.md](upload.md) 队列摘要 API 节）；
- **getField 解包**：`getField(label)` 对 UPLOAD 字段返回 **AstUpload 本体**
  （不透出摘要行装配）——业务侧增删文件 / 挂 handler / 弹窗回填取值的既有
  入口不变；
- **刷新触发边界**（W13-T4 推翻「移除不触发」、W13-T6 修复轮对齐双注册口事实）：
  条目移除（行内 × 与程序 `remove(Item)` 双路同源）现经
  `AstUpload.Listener.onRemoved` 通知——装配单元格以**同一监听实例双口注册**
  （`addListener` 收 onChanged：登记/状态转移/进度；`addRemoveListener` 收
  onRemoved：条目移除——`fireRemoved` 只广播 removeListeners 注册口），摘要行
  两路即时跟随；`clearFinished` / `setFormValue` 依旧不通知（列表成员整批变化/
  值级复位）——摘要行滞后至下一次监听触发；表单值与队列摘要三 API
  （getFileCount/getFailedCount/getFileNames）为拉取口径，恒即时正确。

## 一次性构建

`build()` **成功后**规格冻结：`addFieldSpec` / `clearFieldSpecs` / 再次
`build()` 均抛 IllegalArgumentException。业务侧模式 = 页面初始化时按配置组装
spec 列表 → `build()` → 常驻表单。

**失败可重试**（两阶段展开）：`build()` 先整体构造全部输入组件与规则
（可失败段：SELECT 缺 options、defaultValue 与类型不符在此抛出），全部成功后
才统一落字段（装配段无现实失败路径）。因此任一规格非法抛 IAE 时**无半构建
字段残留**，且抛出前已复位为未构建态——调用方可修正规格
（`clearFieldSpecs` / `addFieldSpec` 重新可用）后再次 `build()`。
（旧行为：构建开始即冻结、失败后永久半构建——已废除。）

```java
import org.swelement.ui.AstDynamicForm;
import javax.swing.JComponent;

AstDynamicForm form = new AstDynamicForm();
form.addFieldSpec(new AstDynamicForm.FieldSpec("批次号", AstDynamicForm.InputType.TEXT).required(true));
form.build();
JComponent batchField = form.getField("批次号");   // 业务侧读取/写入字段值入口（未知标签返回 null）
```

## 运行时规格增删与重建（W9）

build 后运行时增删字段的唯一通道：`removeFieldSpec(String label)` + `rebuild()`
（既有 build 锁定语义零变化——addFieldSpec / clearFieldSpecs / 重复 build 构建后仍抛
IllegalArgumentException）。

- **`removeFieldSpec(label)`**：从规格列表摘除命中的规格（重名取**先登记者**，getField
  同口径；未命中含 null no-op 不抛），**不自动重建**——已构建表单的字段行 / 校验面在
  rebuild 前保持原样（规格与字段区的短暂不一致是调用方显式重建前的过渡态，
  `getField(label)` 即时按剩余规格返回 null）。build 前后均可用。
- **`rebuild()`**：显式解锁重建——清空全部已展开字段（走 `AstForm.clearFields()` 同一
  内部路径）后复用既有 `build()` 按**当前剩余规格**原样重展开。重建语义：运行时改动过的
  字段值 / 可见性 / 错误态**不保留**（新组件实例按 defaultValue 预置，step 分步标记随规格
  保留）；未构建时抛 IAE；重建中规格非法则停在「空字段 + 未构建」态（修正规格后可再
  build）。
- **批量取值回填**：`getValues()` / `setValues(Map)` **继承自 `AstForm`**（W9 新增口，
  同签名同 Map 口径）——按 label 经内部字段值通道聚合/回写；规格展开的九类输入件全部
  实现 FormValueProvider（含 UPLOAD 经摘要单元格委托），故本表单值面无裸件跳过场景。
  子集校验双通道（`validateFields` 全量连带 vs `AstForm.validateField` 范围隔离）的
  选择指引见 [form.md](form.md) 部分校验节。

```java
import org.swelement.ui.AstDynamicForm;

AstDynamicForm form = new AstDynamicForm();
form.addFieldSpec(new AstDynamicForm.FieldSpec("姓名", AstDynamicForm.InputType.TEXT).required(true));
form.addFieldSpec(new AstDynamicForm.FieldSpec("关联工单号", AstDynamicForm.InputType.TEXT)
        .regex("^WO-\\d{4}-\\d{3}$"));
form.build();
form.removeFieldSpec("关联工单号");   // 摘规格不自动重建（字段行保持——过渡态）
form.rebuild();                      // 按剩余规格原样重展开（值复位 defaultValue）
java.util.Map<String, String> values = form.getValues();   // 继承自 AstForm：{"姓名"=...}
```

## 继承面（W13-T1）

`AstDynamicForm` 继承 `AstForm` 的两个 W13 新口，对 **build/rebuild 展开的字段**
同样生效：

- **`setFieldRules(label, rules...)`**：整体替换展开字段的校验规则（旧规则退场、
  既有错误态同步清除）——schema 级 `required`/`regex` 之外运行时收紧/放宽的通道；
- **`addFieldChangeListener(BiConsumer<String, String>)`**：字段值变化监听按
  `AstForm` 同一适配表挂载（AstInput/AstCheckbox 等已适配 7 类变化回调
  `(label, 新值)`；AstSelect/AstInputNumber/AstDatePicker 等未适配件不触发——
  适配表与「不触发的组件」清单见 [form.md](form.md)）；`removeFieldSpec` +
  `rebuild()` 重建后适配器随新字段行重新挂载，监听续用。

```java
import org.swelement.ui.AstDynamicForm;
import org.swelement.ui.AstForm;

AstDynamicForm form = new AstDynamicForm();
form.addFieldSpec(new AstDynamicForm.FieldSpec("批次号", AstDynamicForm.InputType.TEXT).required(true));
form.build();
java.util.function.BiConsumer<String, String> onChange =
        (label, value) -> { /* 已适配字段变化回调 */ };   // 强引用持有（弱引用多播）
form.addFieldChangeListener(onChange);
form.setFieldRules("批次号", new AstForm.MaxLengthRule(12));   // 继承自 AstForm：整体替换
```

## 自检与门禁

`java -ea -cp out org.swelement.ui.AstDynamicForm`（build.bat / run-checks.bat
挂项）：规格守卫（IAE 附值）、一次性展开守卫、九类型展开与默认值落位
（TEXT/NUMBER/DATE/SELECT/CHECKBOX 基础五型 + TEXTAREA/SWITCH/RATE/UPLOAD
扩展四型值往返）、UPLOAD 字段队列摘要行（出现/刷新/failed 变色/空队列不渲染
+ AA 双主题）、`getField` 解包返回 AstUpload 本体、build 失败可重试（失败复位
无半构建残留）、validateForm 继承行为（必勾/正则失败集合）、尺寸档位继承下发
（AstForm.setSize 反射路径）、W9 运行时规格增删与重建（removeFieldSpec 摘规格
过渡态字段行保持/未命中 no-op、rebuild 按剩余规格重展开且值复位 defaultValue、
未构建 IAE、getValues/setValues 继承口三类型默认值落位与往返）、离屏绘制烟雾。
