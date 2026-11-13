# Wave9 批次 C 表单集成 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 表单集成 12 API——四件 FormValueProvider/FormInvalidMarker 化+AstForm 六口+AstDynamicForm 两口。

**Architecture:** 两接口已在库（`ui/FormValueProvider.java:16` getFormValue/setFormValue、`ui/FormInvalidMarker.java:15` setInvalid，15 件已实现）；四件照 AstDatePicker 典范（机器格式值契约）implements 两接口；AstForm 六口围绕既有 `List<FormField> fields`（:522）/`getErrors()`（:980）/校验内部通道落位。

**Tech Stack:** Java 8 Swing / selfCheck 钉（模型断言+Robot 焦点钉）。

**Spec:** `docs/superpowers/specs/2026-11-13-c-form-integration-design.md`

## Global Constraints

- 纯新增 API 零破坏；四件 provider 化=缺陷修复口径（放进 AstForm 从抛 IAE 变可用）
- 值契约：getFormValue 返回**机器格式**字符串（AstDatePicker :48-51 先例——显示格式与值格式分离）；TriStateCheckBox 口径 `"true"/"false"/"null"`；TimePicker `"HH:mm[:ss]"`
- RED=编译红（新 API 不存在→selfCheck 钉先加→build.bat 记录首错→实现→转绿）；探针不入库
- Robot 钉沿用 Wave6 纪律：selfCheckParkCursor 停泊（AstChart ⑬ helper 先例；非继承件按同款自实现）
- 重编译只走 `cmd //c build.bat`（JDK8）——绝不用 PATH 新 JDK 单文件 javac 污染 out/（W7 事故教训）
- 门禁 `cmd //c run-checks.bat`（现 **221** 项；RETRY 后 PASS 合格；两次均败→BLOCKED）；杀冒烟进程 `jps -l` 差集只杀本次 PID（常驻 McpServer 绝不可杀）
- 分支 `feat/c-form-integration`；提交信息中文随库内先例

---

### Task 1: 四件 provider 化

**Files:**
- Modify: `src/org/swelement/ui/AstFloatField.java`（类声明 implements+两接口实现+selfCheck）
- Modify: `src/org/swelement/ui/AstAutoComplete.java`（implements+setInvalid 连动内层+setEnabled 覆写+selfCheck）
- Modify: `src/org/swelement/ui/AstTimePicker.java`（implements+selfCheck）
- Modify: `src/org/swelement/ui/AstTriStateCheckBox.java`（implements+selfCheck）
- Test: 各文件 selfCheck

**Interfaces:**
- Consumes: `FormValueProvider.getFormValue()/setFormValue(String)`、`FormInvalidMarker.setInvalid(boolean)`（接口已在库，签名如上——照 AstDatePicker :450-470 实现典范）
- Produces: 四件 `implements FormValueProvider, FormInvalidMarker`——T2/T3 的表单集成与文档依赖面。

- [ ] **Step 1: RED——四件 selfCheck 各加表单集成钉**

```java
// W9 表单集成钉：放进 AstForm 不抛 IAE+取值回填往返+setInvalid 红框（审计缺陷#8——原 addField 直接 IAE）
{
    AstFloatField ff = new AstFloatField();
    AstForm f = new AstForm();
    f.addField("数值", ff, new AstForm.RequiredRule());   // 修复前此行抛 IllegalArgumentException
    ff.setFormValue("3.14");
    assert "3.14".equals(ff.getFormValue()) : "取值回填往返";
    f.validateForm();                                      // 值已填→无错
    ff.setInvalid(true); /* 断言红框可观测口（组件既有错误态标志/边框色）*/
    ff.setInvalid(false); /* 断言恢复正常 */
}
```

四件同构（TimePicker 用 `"09:30"`/含秒构造用 `"09:30:15"`；TriStateCheckBox 用三态各值；AutoComplete 用建议项值）。Run: `cmd //c build.bat` → 编译红（setFormValue 等符号不存在）记录四件首错。

- [ ] **Step 2: 实现——典范件 AstFloatField 全量，其余三件 delta**

典范（AstFloatField）：

```java
public class AstFloatField extends /*既有父类*/ implements FormValueProvider, FormInvalidMarker {
    /** 表单值契约：机器格式——数值规范字符串（与 getValue 通道一致）。 */
    @Override public String getFormValue() {
        /* 读组件现值通道（文本框内容/内部 value）转字符串——空态返回 ""（AstDatePicker 空态先例） */
    }
    /** 写回：解析失败视为空态（不抛——reset 回填宽容口径）。 */
    @Override public void setFormValue(String v) { /* 写值通道+刷新 */ }
    /** 错误态红框：复用组件既有错误态绘制（无则加 invalid 标志+paint 描边——AstDatePicker setInvalid 先例）。 */
    @Override public void setInvalid(boolean invalid) { /* 更新标志+repaint */ }
}
```

delta 表：

| 件 | getFormValue 口径 | setInvalid | 额外 |
|---|---|---|---|
| AstTimePicker | `"HH:mm[:ss]"`（秒可选构造含秒——读组件时间模型格式化通道） | 组件红框 | 解析回填（DateTimeFormatter，非法→空态） |
| AstTriStateCheckBox | `"true"/"false"/"null"`（三态枚举字符串） | 组件红框 | 回填按字符串映射三态（未知串→null 态不抛） |
| AstAutoComplete | 选中项值（未选中→当前输入文本，与组件取值通道一致——读实现定并在 javadoc 写死） | 红框**同步内层输入框** | **`setEnabled` 覆写连动内层**（审计 :203——setFieldEnabled 现不生效）：覆写内先 super 再内层.setEnabled 同步 |

（四件既有错误态绘制若缺——照 AstDatePicker setInvalid 的 1px 边框先例补最小实现；描边色用语义 token 不硬编码。）

- [ ] **Step 3: 转绿+变异抽查**

Run: 四件 selfCheck 全 OK。变异抽查：FloatField 临时删 setFormValue 实现→往返钉红；AutoComplete 临时删内层连动→setEnabled 钉红；恢复复绿。

- [ ] **Step 4: 门禁+Commit**

Run: `cmd //c run-checks.bat`
```bash
git add src/org/swelement/ui/AstFloatField.java src/org/swelement/ui/AstAutoComplete.java src/org/swelement/ui/AstTimePicker.java src/org/swelement/ui/AstTriStateCheckBox.java
git commit -m "feat(ui): W9-T1——表单四件 provider 化（FloatField/TimePicker HH:mm[:ss]/TriStateCheckBox 三态串/AutoComplete——放进 AstForm 不再抛 IAE；AutoComplete setEnabled 连动内层；值契约机器格式随 DatePicker 先例）"
```

---

### Task 2: AstForm 六口 + AstDynamicForm 两口

**Files:**
- Modify: `src/org/swelement/ui/AstForm.java`（fields :522/getErrors :980/校验内部通道 :440-530 区域/selfCheck）
- Modify: `src/org/swelement/ui/AstDynamicForm.java`（specs 锁定区/selfCheck）
- Test: 两文件 selfCheck

**Interfaces:**
- Consumes: T1 四件 provider 化（六口钉直接用四件做字段件）
- Produces: `validateField(String...)`/`removeField(String)`/`clearFields()`/`setFieldError(String,String)`/`focusField(String)`/`scrollToField(String)`/`getValues()`/`setValues(Map<String,String>)`（AstForm）；`getValues()/setValues(Map)/removeFieldSpec(String)/rebuild()`（AstDynamicForm）——T3 文档引用面。

- [ ] **Step 1: RED——两件 selfCheck 加钉（编译红）**

钉要点：validateField 只亮范围字段（范围外**有错**字段错误不亮——核心判别钉）+返回口径与 getErrors 聚合一致；removeField 后该字段不参与校验+行从布局消失+未命中 no-op（或 IAE——以 spec 未写死处按库内先例：getField 重名取首、越界宽容——**定为未命中 no-op，javadoc 注明**）；clearFields 清空后 getValues 空 Map；setFieldError 红框+getErrors 含该消息+清错通道（setFieldError(label,null) 清）；focusField 焦点落**内层**可聚焦件（Robot/焦点观测钉——FloatField/AstInput A1 转发链路）；scrollToField 视口滚动断言（JScrollPane 视口位置）；getValues/setValues 往返（Map 按 label）+setValues 未命中 label 忽略；DynamicForm 两口同构（removeFieldSpec 后 rebuild，getValues 经内部字段）。

- [ ] **Step 2: 实现（各口语义）**

| 口 | 实现锚点 |
|---|---|
| validateField(labels) | 复用既有校验内部通道（:440-530 区域私有校验/依赖复检）加 labels 过滤——范围外字段错误**不写入**错误态 |
| removeField(label) | fields（:522）移除+fieldsGrid（:56）行移除+错误态清理；未命中 no-op |
| clearFields() | 逐字段移除（复用 removeField 内部路径） |
| setFieldError(label,msg) | msg!=null→字段错误态写入（复用规则错误显示通道）+getErrors 聚合含之；null→清 |
| focusField(label) | 字段的输入件 requestFocusInWindow——provider 件经组件转发（A1 链路/AstInput 先例；无转发能力的裸件直 focus） |
| scrollToField(label) | scrollRectToVisible(字段行 bounds) |
| getValues()/setValues(Map) | 逐字段 FormValueProvider.getFormValue 聚合 / setFormValue 回填；非 provider 字段跳过（javadoc 注明——与 addField 注册面一致） |
| DynamicForm.removeFieldSpec(label)/rebuild() | specs 移除+rebuild=清规格锁重建（既有 build 路径复用）；getValues/setValues 经内部 getField 同 Map 口径 |

- [ ] **Step 3: 转绿+变异抽查**

变异抽查：validateField 临时去过滤→范围隔离钉红；removeField 临时不摘 fieldsGrid 行→布局钉红；恢复复绿。Run: `java -ea -cp "out;lib/*" org.swelement.ui.AstForm` / `org.swelement.ui.AstDynamicForm` 全 OK。

- [ ] **Step 4: 门禁+Commit**

Run: `cmd //c run-checks.bat`
```bash
git add src/org/swelement/ui/AstForm.java src/org/swelement/ui/AstDynamicForm.java
git commit -m "feat(ui): W9-T2——AstForm 六口（validateField 范围隔离/removeField·clearFields 运行时增删/setFieldError 服务端错误/focusField·scrollToField 失败定位/getValues·setValues 批量往返）+AstDynamicForm 两口（getValues·setValues/removeFieldSpec·rebuild——build 锁定语义零变化）"
```

---

### Task 3: 交付面收口

**Files:**
- Modify: demo 表单页（InputPages/FormPages 实际位置）+四件并入既有演示
- Modify: `docs/components/` form/float-field/auto-complete/time-picker/tri-state-check-box/dynamic-form 篇（实际篇名以 `ls docs/components/` 为准）
- Modify: `docs/offline.html`；`CHANGELOG.md`
- Test: 全量门禁

**Interfaces:**
- Consumes: T1/T2 全部 API（各任务 Produces）

- [ ] **Step 1: demo 实景**

表单页一组：「动态增删字段」（removeField/addField 按钮）+「服务端错误」（setFieldError 模拟「工号已存在」）+「部分校验」（validateField 只校手机号——范围外故意留空不红）；四件 provider 化各并入既有表单演示；i18n 新键四源同步（AstMessages.java+三份 properties）。

- [ ] **Step 2: docs+offline+CHANGELOG**

各篇补方法/表单集成节（签名+最小示例真编译——DocSnippetCheck）；offline 各组件段同步+全量模式扫描收口（幽灵=0+12 新名全入）；CHANGELOG 顶部重建空 `[未发布]` 段+feat 条目置段首（W8 先例——新顶降序）。

- [ ] **Step 3: 全量门禁+Commit**

Run: `cmd //c run-checks.bat`（报告实际项数）
```bash
git status --short   # 核对清单（demo/docs/offline/CHANGELOG/AstMessages+properties）
git add <按清单逐项>
git commit -m "docs(ui,demo): W9-T3——表单集成交付面（demo 动态增删+服务端错误+部分校验实景/docs 六篇+offline 全量扫描同步/CHANGELOG [未发布] 段重建+feat 条目）"
```
