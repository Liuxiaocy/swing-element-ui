# 聚合组件首期实施计划（组合层体系 + FormDialog + CrudPage）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 落地组合层体系（composite 包/场景后缀/依赖单向门禁）与首批两件聚合组件 AstFormDialog、AstCrudPage（含 DynamicForm 类型扩展前置与 AstListPage 迁移）。

**Architecture:** 三阶段：Phase1 双线并行（A=基础件 FormValueProvider 清偿+DynamicForm 类型扩展；B=composite 包骨架+DataLoader 契约+FilterBar+FormDialog）；Phase2 单线（C=ListPage 迁移+CrudPage 三通道+DirtyBar）；Phase3 收尾（D=demo 演示+台账+门禁接入）。A 与 B 文件域零交集可并行；C 依赖 B 的 DataLoader/FilterBar 签名。

**Tech Stack:** Java 8 Swing；库内范式（AstForm 校验族/AstDialog 弹层/AstAsyncTasks 异步/selfCheck -ea 像素断言/147 门禁）。

**Spec:** `docs/superpowers/specs/2026-09-30-composite-components-design.md`（§2 标识体系/§3 类型扩展/§4 FormDialog/§5 CrudPage/§7 测试策略）。

## Global Constraints

- 组合层包 `org.swelement.composite`，依赖单向 composite→ui/core/framework，反向禁止（自检 grep 断言）。
- 场景后缀词表封闭：Page/Dialog/Bar/Board/View——ui 包禁用。
- 用户可见文案零裸键走 AstMessages（四份同源：三包+DEFAULTS，键全小写连字符，en 非空）。
- 既有 `AstListPage.bind()` 调用（demo 三处）零改动编译通过=兼容硬标准。
- JDK 1.8（`C:\Program Files\Java\jdk1.8.0_311`）；javac -encoding UTF-8；每任务 `java -ea` 单类自检→`cmd //c build.bat` 全量→run-checks（收尾批）。
- 所有新组件 selfCheck 含像素/交互断言并接入门禁（147→150+）。
- 默认渲染逐位不变约束仅作用于被迁移/被修改的既有组件（ListPage/bind 语义原位）。

---

### Task A（Phase1·worktree feat/comp-types）：FormValueProvider 四连 + DynamicForm 类型扩展

**Files:** Modify `ui/AstSwitch.java`、`ui/AstCheckbox.java`、`ui/AstRate.java`、`ui/AstUpload.java`、`ui/AstDynamicForm.java`、`framework/util/AstMessages.java`、resources 三包、`CHANGELOG.md`

**Interfaces（Produces，下游 B/C 依赖）:**
- `AstSwitch implements FormValueProvider`：`getFormValue()` 返回 "true"/"false"；`setFormValue(String)` 解析（非法值忽略）
- `AstCheckbox` 同上；`AstRate`：数字串（"0".."max"）；`AstUpload`：已入队文件名分号连接串（"a.pdf;b.csv"），setFormValue 清空重置
- `AstDynamicForm.InputType` 新增枚举：`TEXTAREA, SWITCH, CHECKBOX, RATE, UPLOAD`；FieldSpec 不变（现有构造 (label,type,required,regex) + 可选 options/defaultValue——读现状对齐）；build() 对新类型装配对应组件；私造 ValueCheckbox 删除改用 AstCheckbox；build 失败状态复位可重试（原行为：抛异常后永久冻结——改为 catch 复位再抛，javadoc 更新）

**Steps:**
- [ ] RED：四组件各加「未实现 FormValueProvider」断言（反射 `instanceof FormValueProvider` 失败实证）→ 实现（RED-GREEN 每件）
- [ ] RED：DynamicForm selfCheck 新增五类型用例（值往返 getFormValue/setFormValue、SWITCH/CHECKBOX "true" 串、UPLOAD 多文件分号串、TEXTAREA 多行）；ValueCheckbox 删除后既有 CHECKBOX 用例适配（若原类型有 CHECKBOX 的话——读现状，InputType 枚举现有值先 grep 确认，避免与现有关键字撞名）；build 两次（第一次抛后第二次成功）可重试用例
- [ ] i18n：新用户可见文案（如 UPLOAD 字段占位符若需要）键前缀 `form.field.*` 四份同源
- [ ] GREEN 全过后 `cmd //c build.bat`（exit 0）→ 提交 `feat(form): FormValueProvider 四连清偿 + DynamicForm 五类型扩展与可重试 build`
- 边界：**不动 composite/**（并行 agent 在建包）；不动 ui/AstListPage。

### Task B1（Phase1·worktree feat/comp-dialog）：composite 包骨架 + DataLoader 契约 + 边界自检

**Files:** Create `composite/DataLoader.java`（含 PageResult 内嵌或同文件）、`composite/CompositeBoundaryCheck.java`（自检类）；`CHANGELOG.md`

**Interfaces（Produces，C 依赖）:**
```java
package org.swelement.composite;
public interface DataLoader {
    /** 加载一页数据。page 从 1 起；filterParams 为 FilterBar 收集的 label→当前值（可为空 Map）。
     *  实现可在任意线程执行耗时部分，但返回值将被 CrudPage 在 EDT 消费（契约 javadoc 注明：
     *  推荐实现内自己做异步并返回已就绪结果，或同步返回——CrudPage 经 AstAsyncTasks 包装调用）。 */
    PageResult load(int page, int pageSize, java.util.Map<String,Object> filterParams);
    public static final class PageResult {
        public final java.util.List<Object[]> rows; public final int totalCount;
        public PageResult(java.util.List<Object[]> rows, int totalCount) { ... }   // null rows→空列表；totalCount<0 视为 rows.size()
    }
}
```
- `CompositeBoundaryCheck.main`：① grep 等价断言——遍历 `src/org/swelement/`（运行期用 classpath 扫描或源码读?——**用编译期既定事实**：自检反射加载 composite 包所有类，校验其 `getPackage` 依赖…太绕；**落地方案**：自检读自身 classpath 下 ui/core/framework 三包类清单并断言 composite 类的字节码 ConstantPool 无引用？JDK8 无现成 API——**改为工具脚本**：`tools/CompositeBoundaryCheck.java`（javac 编译后由 run-checks 调用，读 src 源码 grep "import org.swelement.composite" 在 ui/core/framework/chart 下零命中，退出码表达）——参照 DocSnippetCheck 先例）② DataLoader/PageResult 契约单测（totalCount 修正规则）

**Steps:** 建包两文件 → 工具类写好（RED：临时在 ui 放一个违规 import 文件验证工具能抓→删）→ build.bat → 提交 `feat(composite): 包骨架 + DataLoader/PageResult 契约 + 边界检查工具`

### Task B2（Phase1·同 worktree）：AstFilterBar

**Files:** Create `composite/AstFilterBar.java`；i18n 四份（键 `filterbar.query`/`filterbar.reset` 等）；`CHANGELOG.md`

**Interfaces:**
```java
public class AstFilterBar extends org.swelement.framework.AstContainerComponent {
    public static final class FilterFieldSpec {
        public FilterFieldSpec(String label, Type type) {...}          // type: TEXT/SELECT/DATE/NUMBER
        public FilterFieldSpec options(java.util.List<String> vals) {...}  // SELECT 用，链式
        public FilterFieldSpec defaultValue(Object v) {...}            // 链式
    }
    public AstFilterBar(FilterFieldSpec... specs)
    public java.util.Map<String,Object> collectParams()                // label→当前值（SELECT 未选/TEXT 空→不含该键）
    public void reset()                                                 // 回默认值并 fire
    public void setOnQuery(Runnable r)                                  // 查询按钮/TEXT 回车触发；reset 后也触发
    public void setOnParamsChanged(Runnable r)                          // 控件值变化即触发（ CrudPage 可选接 load 防抖）
}
```
**Steps:** RED（spec 生成控件数/collectParams 收集/reset 回默认/回车触发/SELECT options）→ 实现（AstGrid 布局+AstInput/AstSelect/AstDatePicker 按类型装配+AstButton 查询/重置）→ i18n 键 → GREEN → build → 提交 `feat(composite): AstFilterBar 声明式筛选条`

### Task B3（Phase1·同 worktree）：AstFormDialog

**Files:** Create `composite/AstFormDialog.java`；i18n（`formdialog.submit/saving` 等）；`CHANGELOG.md`

**Interfaces:**
```java
public class AstFormDialog {
    public AstFormDialog(String title, AstDynamicForm.FieldSpec... specs)
    public AstFormDialog setInitialValues(java.util.Map<String,String> values)  // 链式
    public AstFormDialog setOkText(String t) / setCancelText(String t) / setWidth(int w)  // 链式
    public interface SubmitListener { boolean onSubmit(java.util.Map<String,String> values); }
    public void show(java.awt.Window owner, SubmitListener listener)
    // 快捷门面
    public static void show(java.awt.Window owner, String title, AstDynamicForm.FieldSpec[] specs, SubmitListener l)
}
```
**行为契约（selfCheck 断言逐条）**：校验失败（Required 空提交）→ 不关窗+首个错误字段聚焦（抖动复用 AstForm 既有）→ 补值再提交关窗+listener 收到值；Esc/取消关且不调 onSubmit；initialValues 回填（编辑场景）；宽度设置生效；show 线程 marshal（非 EDT invokeLater）。**V1 不做**异步 loading 按钮（spec §4 有但降级——SubmitListener 返回 false 保窗已覆盖异步场景的同步前置校验，真异步按钮态留 C 批后评估——**修正：spec 承诺了 setAsync，本任务实现**：setAsync(true) 时提交按钮进入 loading（AstButton.setEnabled(false)+文案"保存中…"i18n）由 listener 返回 true 后关窗恢复；listener 抛异常恢复按钮保窗）。
**Steps:** RED 交互断言（AstDialog 卡片查找先例 printUtil selfCheckPreviewUi findPreviewPane）→ 实现（build DynamicForm→makeCard body→validateForm 分支）→ i18n → GREEN → build → 提交 `feat(composite): AstFormDialog Spec 驱动弹窗表单`

### Task C（Phase2·worktree feat/comp-crud，等 A+B 合并后开）：ListPage 迁移 + AstCrudPage

**Files:** Create `composite/AstListPage.java`（自 ui 迁移）、`composite/AstCrudPage.java`；Modify `ui/AstListPage.java`→薄弃用别名；`CHANGELOG.md`

**Interfaces:**
```java
// composite/AstListPage：内容 = 现 ui/AstListPage 全量（四槽+bind 原语义），包声明改、javadoc 补
// ui/AstListPage：
@Deprecated public class AstListPage extends org.swelement.composite.AstListPage { public AstListPage() { super(); } }

// composite/AstCrudPage
public class AstCrudPage extends AstListPage {
    public AstCrudPage()                                                // table 槽自动建 AstTable（列经 setColumns 配）
    public AstCrudPage setColumns(AstTableColumn... cols)               // 链式
    public AstCrudPage setDataLoader(DataLoader l)                      // 切换异步模式；未设=内存（配 setData 全量）
    public void setData(java.util.List<Object[]> allRows)               // 内存模式数据源（bind 的现代化替，bind 保留 static 兼容）
    public void reload()                                                // 当前页重载（双模式）；内存模式重切片
    public AstCrudPage onCreate(java.lang.Runnable r)                   // 工具栏「新增」PRIMARY 按钮
    public AstCrudPage setRowEditor(BiConsumer<AstTable,Integer> ed)   // 行双击→ed(table, rawRow)
    public AstCrudPage setDeleteConfirm(Consumer<int[]> rawRows)        // 选中→MessageBox.confirm→回调→reload
    public AstCrudPage setRowSelection(int mode)                        // NONE/SINGLE/MULTI 常量
    public AstCrudPage setFilterFields(AstFilterBar.FilterFieldSpec... specs)  // 自动生成 FilterBar 槽并接线
    public AstCrudPage setDirtyBarEnabled(boolean b)                    // 默认 true
    public java.util.Map<String,Object> currentFilterParams()           // FilterBar.collectParams 快照
}
```
**行为契约（selfCheck 断言）**：内存模式（setData+翻页切片）；loader 模式（翻页/查询带 page/pageSize/params 调用、totalCount 驱动分页页数、load 抛异常→AstNotification error 且不炸当前数据）；FilterBar 接线（查询→第 1 页、重置→默认值、params 键正确）；onCreate 按钮→runnable；rowEditor 双击回调；delete 确认流程（confirm 接受/取消两路）；DirtyBar（编辑后出现计数条→提交 commitDirtyRows 后消失/放弃同；setEnabled(false) 回退）；bind() static 原语义回归（迁移前后行为一致——迁移前先跑基线快照）。
**Steps:** ①跑 demo bind 三处基线（迁移前 ListPage selfCheck 快照留证）→ 迁移 composite 版+ui 别名→ 全 build（demo 零改动编译过=兼容证明）→ 提交 `refactor(composite): AstListPage 迁移 + ui 弃用别名`；②CrudPage 三通道+DirtyBar RED-GREEN → 提交 `feat(composite): AstCrudPage 三通道工作台`

### Task D（Phase3·主 worktree）：demo + 台账 + 门禁收尾

**Files:** Modify `ComponentShowcase.java`（「聚合组件」新分类：CrudPage 演示节——双模式切换按钮/CRUD 全流程/DirtyBar；FormDialog 演示节——新增/编辑回填/异步）、`docs/framework/api-checklist.md`（组合层分区）、`README.md`（组件表两行）、`docs/components/`两页（formdialog.md/crudpage.md，DocSnippetCheck 片段真编译）、`run-checks.bat`（+3：FormDialog/CrudPage/CompositeBoundaryCheck，编号 147→150 全量重排）、`CHANGELOG.md` 总条目；Demo i18n 新键 `demo.crudpage.*`/`demo.formdialog.*` 四份同源

**Steps:** 演示节（--selfcheck 过）→ 文档两页+台账 → run-checks 重排（**注意 CRLF**，sed 后恢复 `\r`）→ `cmd //c build.bat && cmd //c run-checks.bat` ALL 150 PASSED → CHANGELOG → 提交 → 主线合并流程照旧（CHANGELOG 冲突并集）。

---

## Self-Review 记录

- Spec 覆盖：§2→B1（包/契约/边界工具；后缀词表在 B1-C 的 javadoc 与 D 的台账落）+D；§3→A；§4→B3（setAsync 保留）；§5→C（类关系/三通道/DirtyBar/bind 兼容）；§6 文件清单与各任务 Files 一致；§7 断言散入各任务；§8 不做。无缺口。
- 类型一致：DataLoader/PageResult 在 B1 定义、C 消费同签名；FilterFieldSpec B2 定义、C setFilterFields 消费；FieldSpec 沿用 AstDynamicForm 现有名（A 扩展枚举不造新类）。
- 并行安全：A（ui 五文件）∩ B1-B3（composite 新文件+i18n）文件域零交集；i18n 四份同源两域都可能追加——**冲突预案**：A 与 B 各自分支内自洽，主线合并时 properties/AstMessages 冲突取并集后跑 AstMessages 自检兜底（本次会话已验证该流程）。
