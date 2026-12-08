# 构造失败不留孤儿监听器 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 组件构造器因参数校验抛异常之后，构造了一半的对象不再留在主题、语言两个监听表里；并用一个普查把这条规则钉住。

**Architecture:** 基类 `AstAbstractComponent` 提供 `failConstruction`（两个重载）：先把自己从两张注册表里摘掉，再返回要抛的异常。构造器里直接写的校验改成 `throw failConstruction(message)`；校验写在 setter 或辅助方法里的，构造器在调用处包一层 `try/catch` 原样重抛；缺显式校验的补上。检查写进 `AstAbstractComponentTest`：一个最小复现，加一个普查——从编译产物里枚举基类的全部后代，对每个带参公共构造器拿坏实参真调一遍，抛出之后按同一性查两张表。

**Tech Stack:** Java 8、JUnit 4、Python 3（三份一次性的改写脚本，放在 `tmp-scratch/`，不入库）。

**Spec:** `docs/superpowers/specs/2026-12-08-construction-failure-leaves-no-listener-design.md`；规范 `docs/superpowers/specs/component-design-guidelines.md` §9.2、§12.1。

## Global Constraints

- JDK 8 是基准工具链（`C:\Program Files\Java\jdk1.8.0_311\bin`）。提交前必须跑全量门禁（后台运行，约 20 分钟）：`build.bat` → `python tools/run-checks.py` → `python tools/run-checks.py --junit` → `run-tests.bat`。
- **不按任务单独提交。** 由最后的任务统一跑门禁、统一提交，在分支上，不推送。
- Java 源文件和多数 Markdown 是 CRLF；新写的 Java 文件先用 LF 写、再转 CRLF（`python tmp-scratch/to-crlf.py <file>`）。改动保持原换行符，按字节核对。
- 编译和自检串行执行：动手前确认没有别的编译或自检在跑。不要结束任何不是自己启动的 Java 进程，尤其不要碰 `org.swelement.mcp.McpServer`。
- 已有的 `selfCheck` 只能改已有断言。本计划不改任何 `selfCheck`。
- JUnit 放 `test/java/org/swelement/framework/`，用 `org.junit.Assert` 断言，不开窗口，不断言像素，不依赖运行机器的默认设置。
- 文档里不手写数量；取证数字只作为当时的快照出现在设计文档、决策日志、本计划的执行记录和 CHANGELOG 里。
- 提交格式 `<type>(<scope>): 中文描述`。

## 背景事实（实现时不要偏离）

- 基类构造器（`AstAbstractComponent.java`，`protected AstAbstractComponent()`）的顺序是：建 `AnimationManager`、`ThemeManager.ensureDefaultTheme()`、全局安装滚动条 UI、`ThemeManager.addThemeChangeListener(this)`、`AstMessages.addLocaleChangeListener(this)`、`initComponent()`。
- 两张表都是 `WeakListenerList`（`org.swelement.core`），有 `snapshot()`、`contains()`、`liveCount()`；`ThemeManager.listeners` 和 `AstMessages.localeListeners` 是私有静态字段。
- `ThemeManager.fireThemeChanged` 对每个监听器兜底 `RuntimeException` 并往 `System.err` 打一行。
- 普查在 `org.swelement.framework` 包里，按字段名反射读两张表；字段改名时测试报 `NoSuchFieldException`，不会静默空过。
- 普查枚举的是 `org.swelement` 下的全部包（列目录，不写死名单），不限于 `ui`、`composite`；别处目前没有基类的后代。
- 异常在 `this(…)` 的实参表达式里抛出时（`AstIcon(int, Color, int)` 的 `typeOf(type)`），基类构造器还没跑，对象还没登记——这类不用改。
- `docs/superpowers/` 下的文档不受文档门禁校验；`docs/deep-dive` 受 `DocSnippetCheck` 校验（链接必须存在）。`docs/offline.html` 由 `python docs/generate-offline.py` 生成，文档改动后重新生成。
- 单跑一个依赖产品类的 JUnit 类：`python tmp-scratch/run-agent-test.py . <测试源路径> <FQCN>`（不重建 `out/`）。改了产品类之后，先把改到的类手工编译进 `out/`：`javac -encoding UTF-8 -nowarn -cp out -d out <源文件…>`，基类和调用方放在同一次编译里。
- 结构化普查工具是 `tmp-scratch/probe2/CtorCensus.java`（javac 自带的语法树接口，一次性，不入库）：
  `java -cp "C:/Program Files/Java/jdk1.8.0_311/lib/tools.jar;D:/…/tmp-scratch/probe2-out" CtorCensus <工作树根> <tsv>`，输出 `CTOR`/`THROW`/`RISK` 三种行。带 `;` 的类路径要写盘符路径。

## 文件结构

| 文件 | 职责 | 任务 |
|---|---|---|
| `test/java/org/swelement/framework/AstAbstractComponentTest.java`（改写） | 最小复现 + 构造器普查 | 1 |
| `src/org/swelement/framework/AstAbstractComponent.java` | 两个 `failConstruction` | 1 |
| `src/org/swelement/{ui,composite}/*.java`（`ui` 34 个、`composite` 13 个） | 88 处 `throw` 改写（脚本） | 1 |
| `src/org/swelement/{ui,composite}/*.java`（`ui` 14 个、`composite` 1 个） | 13 个构造器包一层、3 个构造器补校验（手写） | 1 |
| `src/org/swelement/ui/AstSplit.java`、`composite/AstChecklistCard.java`、`composite/AstIqcCard.java` | 三处守卫的注释改写 | 1 |
| `docs/superpowers/specs/component-design-guidelines.md`、`docs/decision-log.md`、`CHANGELOG.md`、`docs/deep-dive/{listener-lifecycle,theme,selfcheck-system}.md`、`docs/offline.html` | 文档对齐 | 2 |

---

### Task 1: 普查先红，再改到绿

**Files:**
- Modify: `test/java/org/swelement/framework/AstAbstractComponentTest.java`
- Modify: `src/org/swelement/framework/AstAbstractComponent.java`
- Modify: 见上面的文件结构表

**Interfaces:**
- Produces: `AstAbstractComponent.failConstruction(String)`、`failConstruction(RuntimeException)`，都是 `protected final`

- [x] **Step 1: 确认没有别的编译或自检在跑，工作区是干净的**

Run（Git Bash，工作树根）: `tasklist //FI "IMAGENAME eq java.exe" //FO CSV //NH && git status --short && echo "exit=$?"`

Expected: 只有 `McpServer` 那一个 Java 进程；`git status` 无输出。

- [x] **Step 2: 取红灯**

普查测试的最终源码里，探针类 `Rejecting` 用的是 `failConstruction`；取红灯时用它的一个变体——探针改回裸的
`throw new IllegalArgumentException("title must not be empty")`（基类还没有 `failConstruction`），泄漏清单不设上限。
变体从 `tmp-scratch/` 编译，不动工作区。

Run: `python tmp-scratch/run-test-full.py <工作树根> <变体源码> org.swelement.framework.AstAbstractComponentTest <输出文件>`

Expected: `Tests run: 2,  Failures: 2`。最小复现失败在「构造失败的对象不得留在主题表里」；普查失败，消息里逐条列出泄漏的构造器。

- [x] **Step 3: 基类加两个方法**

`AstAbstractComponent` 的构造器之后、`// ==================== 主题` 之前加：

```java
    /**
     * 构造器里的参数校验失败时用它抛（规范 §9.2）：先把自己从主题、语言两个进程级注册表里摘掉，
     * 再返回要抛的异常。基类构造器先登记监听、后跑子类构造体，直接 {@code throw new IllegalArgumentException}
     * 会让构造了一半的对象留在注册表里，继续接收广播。
     * <p>只摘监听，不调 {@link #dispose()}——那会触发子类钩子 {@link #onDispose()}，而子类字段还没初始化完。
     * 调用点保持 {@code throw failConstruction(message)} 的写法：编译器据此知道后面的代码不会执行。
     *
     * @param message 异常消息
     * @return 待抛出的 IllegalArgumentException
     */
    protected final IllegalArgumentException failConstruction(String message) {
        ThemeManager.removeThemeChangeListener(this);
        org.swelement.framework.util.AstMessages.removeLocaleChangeListener(this);
        return new IllegalArgumentException(message);
    }

    /**
     * 校验写在别的方法里时用它：构造器把参数交给会校验的 setter 或辅助方法，调用处写成
     * {@code try { ... } catch (RuntimeException e) { throw failConstruction(e); }}——先摘监听，
     * 再把那个异常原样抛出，类型和消息都不变。
     *
     * @param e 构造期间抛出的异常
     * @return 同一个异常
     */
    protected final RuntimeException failConstruction(RuntimeException e) {
        ThemeManager.removeThemeChangeListener(this);
        org.swelement.framework.util.AstMessages.removeLocaleChangeListener(this);
        return e;
    }
```

Expected（只加基类、别的不动）：`Tests run: 2,  Failures: 1`。最小复现转绿；普查仍红，泄漏条数和 Step 2 相同。

- [x] **Step 4: 88 处直接 `throw` 改写（脚本）**

Run:

```
python tmp-scratch/fail-construction-rewrite.py . tmp-scratch/ctor-census.tsv --dry-run; echo "exit=$?"
python tmp-scratch/fail-construction-rewrite.py . tmp-scratch/ctor-census.tsv; echo "exit=$?"
```

Expected: 两行输出都是 `replaced 88 of 88 positions in 47 files, joined 2 split call(s)`。脚本按结构化普查给出的位置逐处替换，先核对那一行确实只有一个 `throw new IllegalArgumentException(`，对不上就断言失败、不写文件；原先断成两行的两处调用并回一行。

把改到的源文件连同基类一起编译进 `out/`，重跑 Step 2 的命令（这次用最终源码）。

Expected: `Tests run: 2,  Failures: 1`。泄漏大幅下降，剩下的都是「校验在别的方法里」和「缺显式校验」两类。

- [x] **Step 5: 手写改动（脚本，逐处断言只匹配一次）**

Run:

```
python tmp-scratch/wrap-ctors.py . --dry-run; echo "exit=$?"
python tmp-scratch/wrap-ctors.py .; echo "exit=$?"
```

Expected: 两行输出都是 `18 replacements in 15 files`。内容是设计文档 §3.3、§3.4 的两张表，逐处的新旧文本见附录 A。

把改到的源文件编译进 `out/`，重跑 Step 2 的命令。

Expected: `OK (2 tests)`。

- [x] **Step 6: 结构化复查**

Run: 重新跑一遍 `CtorCensus`，输出到新文件。

Expected: 公共构造器里的 `throw` 全部是方法调用——`throw failConstruction(…)` 在语法树里不是 `new`，直接 `new IllegalArgumentException` 为零。

- [x] **Step 7: 在另外两个 JDK 上跑**

Run: `RUN_JDK_BIN=<jdk>/bin python tmp-scratch/run-agent-test.py . test/java/org/swelement/framework/AstAbstractComponentTest.java org.swelement.framework.AstAbstractComponentTest`

Expected: Temurin 8u514、JDK 26 上都是 `OK (2 tests)`。

- [x] **Step 8: 变异检查**

Run: `python tmp-scratch/mutation-ctor.py <工作树根>`

Expected: 8 个变异全部被普查杀死，恢复之后又是 `OK (2 tests)`。变异是：一处直接 `throw` 退回 `new IAE`；一个委托构造器拆掉 `try/catch`；`AstTabs`、`AstTextArea` 的校验各删一处；两个 `failConstruction` 各删掉摘监听；`AstQrCode` 的 catch 里改成 `throw e`；`failConstruction(String)` 只摘主题监听。

- [x] **Step 9: 三处守卫的注释**

`AstSplit.applyDividerTheme`、`AstChecklistCard.syncResultBar`、`AstIqcCard.syncVerdictBar` 的行尾注释原写「构造未完成的孤儿监听器（构造抛出后残留）」，改成「兜底：字段未就绪时……（构造失败已由 failConstruction 摘监听）」。守卫本身不动。

### Task 2: 文档

**Files:**
- Modify: `docs/decision-log.md`（先于规范正文）
- Modify: `docs/superpowers/specs/component-design-guidelines.md`（§9.2 加一条）
- Modify: `CHANGELOG.md`（`[未发布]` 顶部，行为变更单列）
- Modify: `docs/deep-dive/listener-lifecycle.md`（§4 三段式）、`docs/deep-dive/theme.md`（§5）、`docs/deep-dive/selfcheck-system.md`（§4）
- Create: `docs/superpowers/specs/2026-12-08-construction-failure-leaves-no-listener-design.md`、本计划
- Modify: `docs/offline.html`（`python docs/generate-offline.py`）

- [x] **Step 1: 决策日志**
- [x] **Step 2: 规范 §9.2**
- [x] **Step 3: CHANGELOG**
- [x] **Step 4: 三篇深度解析**
- [x] **Step 5: 设计文档、计划入库；重新生成 `docs/offline.html`**

### Task 3: 审查、全量门禁、提交

- [x] **Step 1: 两位只读审查者**（正确性与完整性、质量与惯例），按严重程度处理意见。两边都没有阻塞和重要问题；
  小意见处理完之后重跑了 Step 5–Step 8，结果不变（见执行记录）。
- [ ] **Step 2: 全量门禁**

Run（Git Bash，工作树根，后台）:

```
cmd //c build.bat > tmp-scratch/gate-ctor-build.log 2>&1; echo "build exit=$?" >> tmp-scratch/gate-ctor-build.log
python tools/run-checks.py > tmp-scratch/gate-ctor-gate.log 2>&1; echo "gate exit=$?" >> tmp-scratch/gate-ctor-gate.log
python tools/run-checks.py --junit > tmp-scratch/gate-ctor-junit.log 2>&1; echo "junit exit=$?" >> tmp-scratch/gate-ctor-junit.log
cmd //c run-tests.bat > tmp-scratch/gate-ctor-runtests.log 2>&1; echo "run-tests exit=$?" >> tmp-scratch/gate-ctor-runtests.log
```

Expected: 四个阶段的退出码都是 0，`ALL … CHECKS PASSED`、`JUnit: OK (… tests)`、`ALL JUNIT TESTS PASSED`（项数以门禁输出为准）。

- [ ] **Step 3: 提交**

`fix(framework,ui,composite): 构造器校验失败不再把半成品留在监听表里，基类提供 failConstruction`

## 执行记录

基线是分支提交 `a83b19da`（滚动条下沉）。各步的实际结果：

| 步骤 | 结果 | 普查报出的泄漏 |
|---|---|---|
| Step 2 红灯（未做任何改动） | `Tests run: 2, Failures: 2` | 324 处，73 个构造器、59 个类（`ui` 248 处、`composite` 76 处） |
| Step 3 只加基类 | `Tests run: 2, Failures: 1` | 324 处，和红灯相同——最小复现转绿，产品还没改 |
| Step 4 改写 88 处之后 | `Tests run: 2, Failures: 1` | 48 处，16 个构造器、14 个类，全在 `ui` |
| Step 5 手写改动之后 | `OK (2 tests)` | 0 |

- Step 4 之后剩下的 16 个构造器：`AstBarcode`、`AstBreadcrumb`、`AstBulletChart`、`AstCalendarHeatmap`、`AstHeatmap`、
  `AstPageHeader`、`AstQrCode`（两个构造器）、`AstSelect`、`AstSteps`、`AstTable`（两个）、`AstTabs`、`AstTextArea`、
  `AstTransfer`、`AstTreeSelect`。和设计文档 §3.3、§3.4 的两张表一致；表里的 `AstFilterBar` 是顺着结构化结果补的，
  普查够不着它。
- Step 6：公共构造器里的 `throw` 共 105 处，异常类型一栏全是「方法调用」，直接 `new IllegalArgumentException` 为零。
- Step 7：Temurin 8u514、JDK 26 上都是 `OK (2 tests)`。
- Step 8：8 个变异全部被杀死，恢复后 `OK (2 tests)`。
- 设计过程中的一次返工：第一版普查只做「整组实参都坏」，只扫构造器体的结构化普查也漏了委托校验这一类；
  是副本演练（88 处改完之后普查仍剩二十多处）把缺口暴露出来的，普查因此加了「逐个参数单独放坏」和
  「超长」「非 ASCII」两种字符串坏值，设计文档 §2 记了这笔。
- 审查之后改的：普查的包名单从写死的五个包改成列目录（以后多一个装组件的包，普查自动跟上）；超时和
  「构造成功、`dispose()` 却抛了」各自成一个结果类型，不再靠字符串前缀识别，也不和构造失败混在一起；
  逐个放坏的说明前缀、超长字符串的长度提成常量，`hostileValue` 去掉一个没用到的参数；`AstTransfer` 的
  注释挪到调用行，三处守卫的注释缩短；规范 §9.2 补上 `this(…)` 实参表达式这个例外；设计文档写明普查的
  三条边界（只看两张表、不钉异常类型和消息、坏实参只有这几种）。改完 Step 5–Step 8 重跑：`OK (2 tests)`，
  三个 JDK 都过，8 个变异仍全部被杀死。

## 附录 A：Step 5 的逐处改动（`wrap-ctors.py` 的替换表）

校验在别的方法里——调用处包一层（13 个构造器）：

| 文件 | 原文 | 改后 |
|---|---|---|
| `ui/AstBreadcrumb.java` | `public AstBreadcrumb(List<String> items) { setItems0(items);` | 花括号后换行，`setItems0(items);` 包进 `try { … } catch (RuntimeException e) { throw failConstruction(e); }` |
| `ui/AstBulletChart.java` | `public AstBulletChart(BulletRow... rows) {` 体内一行 `setRows(rows);` | 同上，包 `setRows(rows);` |
| `ui/AstCalendarHeatmap.java` | `setData(data); setColorScale(scale);` | 两行一起包进 `try` |
| `ui/AstHeatmap.java` | `setData(data); setColorScale(scale);` | 两行一起包进 `try` |
| `ui/AstPageHeader.java` | `public AstPageHeader(String content) { setContent(content); }` | 展开成多行，`setContent(content);` 包进 `try` |
| `ui/AstQrCode.java` | `this.symbol = encode(text, level);` | 包进 `try` |
| `ui/AstSteps.java` | 构造器末尾 `setSteps0(steps);` | 包进 `try` |
| `ui/AstTable.java` | `this.model = new AstTableModel(Arrays.asList(cols));`、`…(Arrays.asList(a));` | 各自包进 `try`；`AstTable(Column[])` 的 `@throws` 说明补上「或包含 null 元素」 |
| `ui/AstTransfer.java` | `allItems.putAll(assembleItems(items));` | 包进 `try` |
| `ui/AstTreeSelect.java` | `this(); setTree(root);` | `setTree(root);` 包进 `try` |
| `ui/AstBarcode.java` | `this.symbols = encode(text);` | 包进 `try` |
| `composite/AstFilterBar.java` | `ControlBuilt built = createControl(s);` | 拆成声明加赋值，赋值包进 `try` |

缺显式校验——补上（3 个构造器）：

| 文件 | 改动 |
|---|---|
| `ui/AstSelect.java` | `this(false, false);` 之后加 `if (labels == null) throw failConstruction("labels must not be null");`，javadoc 补 `@throws` |
| `ui/AstTabs.java` | `this();` 之后加 `if (tabTitles == null) throw failConstruction("tabTitles must not be null");`，javadoc 补 `@throws` |
| `ui/AstTextArea.java` | 开头加 `rows < 0`、`columns < 0` 两个检查（消息沿用 `"rows: " + rows`、`"columns: " + columns`），javadoc 补 `@throws` |
