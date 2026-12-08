# 日志门面 AstLog 与文案两处同步（批次二 · 4）设计

- **日期**：2026-12-08
- **状态**：已确认（用户 2026-12-08 确认五点：行格式、演示页输出不走日志、删除 `DEFAULTS`、设计文档与计划写好后直接开工、批次内顺序 4 → 5 → 6）
- **关联**：整改路线 `docs/superpowers/specs/2026-12-07-standards-revision-and-remediation-design.md` §5「批次二 · 4」；
  规范 §10（日志）、§11（国际化）、§12.4（门禁）；决策日志「日志门面 `AstLog` 与文案两处同步（2026-12-08）」
- **范围**：新增 `org.swelement.core.AstLog`，迁移产品代码里全部控制台直写，删除文案的代码内嵌默认表和 `zh_CN` 包，
  加一道静态门禁。无公共 API 变更；控制台输出的行格式变了（§3.2）。

## 1. 背景

规范 §10 规定产品代码只经 `AstLog` 输出日志，§11 规定文案两处同步，两条都标着「迁移中」。现状是：

- 产品代码里到处直接写 `System.err`，没有级别、没有统一出口，使用方没法接到自己的日志框架。
- 英文 Windows（Cp1252）上，产品往 `System.err` 打的中文变成问号（D27 落地记录第 3 条）。
- 每加一个文案键要同步四处（三份 properties 加代码里的 `DEFAULTS` 表），`AstMessages.java` 五千行里约三千四百行是这张表。

## 2. 现状取证（2026-12-08）

用脚本按「第一个 `selfCheck(` 或 `main(` 之前是产品代码」的口径统计 `src/org/swelement`。

**控制台直写**：

- 门禁分界之内的写操作共 75 处，分布在 41 个文件：`ui` 25、`composite` 40、`framework` 7、`core` 3；
  另有 `PrintUtil` 打印预览面板里的 2 行在分界之外的盲区里（评审发现，§3.5），合计 77 处、42 个文件。
- 按写法分：`System.err.println(…)` 63 处，其中 6 处后面紧跟 `e.printStackTrace(System.err)`；不带参数的 `printStackTrace()`
  5 处（其中 4 处紧跟在一条 `println` 之后，1 处是调试用的 `new Exception(…).printStackTrace()`）；
  挂在系统属性 `ac.debug` 下的调试打印 2 处（`AstAutoComplete` 往标准输出，`AnimatedPopup` 往标准错误）。
- 按内容分：被隔离的监听器或回调异常（约 40 处）、回调失败后保持原流程（约 10 处）、丢了工作的失败、
  被忽略的调用、没有窗口可提示时改为留痕（`AstCrudPage`、`AstRecordList`、`AstWorkOrderReportPage`）。
- 行格式有两种：`[AstXxx] 消息` 和 `AstXxx: 消息`。另有一行自检辅助方法里的诊断（`AstInteractiveComponent`，写在 `selfCheck` 之前、以 `[FOCUSRING]` 开头、消息里有 `assert`），标签不是类名，照常迁移、标签留在消息里。另有 `AstDialog` 的两处产品直写藏在卡片内部类重写的 `selfCheck()` 之后，
  按原分界口径数不到，是分界收紧后由门禁报出来的（§3.5）。
- 演示页（`demo` 包）另有 6 处 `System.out.println`，是演示程序往控制台打的结果，不是日志。`demo`、`agent` 两个包不进产品 jar。
- 自检代码里的 363 处直写不动：自检截获 `System.err` 做断言，或往控制台打诊断。

**依赖这些行的地方**（迁移时必须同步）：

- 自检里断言告警行文字的只有 5 处：`AstCrudPage`、`AstMasterDetailView`、`AstWorkOrderReportPage` 各断言行里带 `[AstXxx]` 前缀；
  `AstInputNumber`、`AstTable` 断言行里带 `theme listener`。
- `tools/run-checks.py` 用 ASCII 标记 `[AstMessages]` 识别自检输出里的缺键告警，见了就判失败；`AstMessagesTest` 同样认这个前缀。
- `UiVerifyTool` 把含 `Exception`、`AssertionError`、`FAILED` 的行收进「疑似失败行」，判定以退出码为准，行格式变了不影响结论。

**文案**：

- `AstMessages.java` 共 5082 行，`DEFAULTS` 表从第 78 行到约第 3460 行。
- `messages.properties`、`messages_zh_CN.properties`、`messages_en.properties` 各约 198 KB、三千三百多行；`zh_CN` 包和基础包只差文件头的注释。
- 取值链四级：当前语言包 → 基础包 → `DEFAULTS` → 键名并告警一次。`ResourceBundle` 的父链本来就通到基础包，第二级是重复查找。
- `DEFAULTS` 的存在理由是早先的一条裁定「任何情况下不出现裸键，中文默认」：类路径上的 properties 过期或缺失时，界面仍显示中文。
  这次按路线图删掉它，理由是打包已经拷全部资源文件并在验收里断言（D27 裁定 4），资源缺失是打包或部署的错误，应当暴露出来。
- 提到四处同步的文档：规范 §11、`CONTRIBUTING.md`、`docs/deep-dive/i18n.md`、`docs/migration-guide.md`、
  `docs/components/modelstatus.md`；源码注释 3 处（`AstWorkOrderReportPage`、`ShowcaseKit`、`AstModelStatus`）、
  `messages.properties` 里的历史注释、`setup-idea.bat` 的一句提示。`docs/framework/i18n.md` 写的本来就是三级回落。

## 3. 设计

### 3.1 `AstLog` 的接口

放在 `org.swelement.core`（最底层、零依赖；`ThemeManager`、`AnimationClock`、`AsyncTasks`、`AstMessages` 都要用它）。

```java
public final class AstLog {
    public enum Level { DEBUG, INFO, WARN, ERROR }
    public interface Sink {
        void log(Level level, String logger, String message, Throwable thrown);
    }
    public static Logger get(String name);
    public static Logger get(Class<?> owner);          // 名字取类的简单名
    public static void setSink(Sink sink);            // null 恢复默认输出端
    public static void setLevel(Level level);         // 阈值，低于它的级别不输出
    public static Level getLevel();
    public static boolean enabled(Level level);

    public static final class Logger {
        public void debug(String message);
        public void debug(String message, Throwable thrown);
        public void info(String message);
        public void info(String message, Throwable thrown);
        public void warn(String message);
        public void warn(String message, Throwable thrown);
        public void error(String message);
        public void error(String message, Throwable thrown);
    }
}
```

- 阈值在类初始化时读系统属性 `swing.element.log.level`（取值 `debug`、`info`、`warn`、`error`，不分大小写），
  缺省或写错了用 `info`。`setLevel` 可以在运行期改。`swing.element.` 这个前缀和已有的 `swing.element.checks` 一致。
- 使用方接入自己的日志框架：实现 `Sink`，调一次 `setSink`。`Sink` 收到的是结构化的级别、来源、消息和异常，格式由使用方定。
- 每个类取一个记录器当静态字段：`private static final AstLog.Logger LOG = AstLog.get(AstSelect.class);`。

### 3.2 默认输出端

每次输出**现取** `System.err`，不缓存。自检和 JUnit 会临时用 `System.setErr(...)` 换掉它来截获输出，缓存了就截不到。

行格式：`[级别] 来源: 消息`，例如：

```
[WARN] ThemeManager: theme listener org.swelement.ui.AstForm$38 threw: java.lang.RuntimeException: listener-boom
[ERROR] AsyncTasks: background task failed
java.lang.RuntimeException: boom
	at ...
```

带异常的调用在消息行之后跟异常的栈轨迹，和 `printStackTrace` 的输出一样。

编码：目标是「中文不变问号，也不给能显示中文的控制台添乱」。

- 目标编码取 `System.err` 自己的编码：JDK 18 起有 `PrintStream.charset()`，直接取；更早的 JDK 没有这个方法，取平台默认字符集
  （那些版本上，控制台流通常用它）。系统属性 `swing.element.log.encoding` 可以指定编码，优先级最高。
  两者和 `System.err` 的实际编码不一致时，结果和迁移前一样，最坏是该显示的字符被转义，不会丢信息。
- 消息里的字符目标编码都能编，就原样交给 `System.err.println`，由它按自己的编码写，和迁移前完全一样。
- 有编不了的字符，把它们换成 `\uXXXX` 转义再写。ASCII 部分（键名、类名、英文消息）照常可读，信息不丢。
- 异常的栈轨迹按同样的规则处理。
- 自检用显式 UTF-8 的流截获 `System.err` 再断言中文时，截获期间把 `swing.element.log.encoding` 设成 UTF-8：
  JDK 17 及更早的版本上取不到流的编码，会按平台默认字符集把中文转义（规范 §12.3）。

### 3.3 迁移 77 处

逐处改写，消息正文一字不动，只做三件事：去掉行首的 `AstXxx: ` 或 `[AstXxx] ` 前缀（它变成了「来源」；`[AstCheckbox.Group]` 这类嵌套类的标签变成带点号的记录器名），
`System.err.println(…)` 换成记录器的方法，紧跟的 `printStackTrace` 并进同一次调用。

| 原来的写法 | 改成 | 处数 |
| --- | --- | --- |
| 监听器或回调抛了异常，库兜住继续跑（`… listener … threw`、`… threw (ignored)`、`beforeCloseHandler threw (kept open)`） | `warn`，只打一行 | 约 40 |
| 回调失败后保持原流程，原来另打栈轨迹（`select callback failed; keeping …` 等） | `warn`，带异常 | 6 |
| 丢了工作的失败（`AsyncTasks` 两处、`onReport async threw (entry not recorded)`、`ReportListener threw (entry not recorded)`） | `error`，带异常 | 4 |
| 动画监听器抛异常，时钟把它摘出去（`AnimationClock`） | `error`，只打一行（原来就没有栈轨迹） | 1 |
| 被忽略的调用（`已忽略`）、没有窗口可提示改为留痕、缺文案键、语言监听器容错 | `warn` | 约 18 |
| `ac.debug` 下的两处调试打印 | `debug`，调用处保留 `isDebugEnabled()` 判断（其中一处要现算尺寸，不该无条件拼字符串）；`ac.debug` 这个开关不再需要，由阈值控制 | 2 |

级别只有 warn 和 error 两档实际用到；`info` 留给使用方接入后自己的日志。

连带改动：

- `AstCrudPage`、`AstMasterDetailView`、`AstWorkOrderReportPage` 的自检：断言里的 `[AstXxx]` 改成 `AstXxx`。
- `tools/run-checks.py`：`MISSING_KEY_MARK` 从 `[AstMessages]` 改成 `AstMessages:`。
- `AstMessagesTest`：同样改标记。

### 3.4 文案两处同步

取值链变成两级：当前语言包（`ResourceBundle` 的父链通到基础包）→ 键名，并每键告警一次。

- 删除 `DEFAULTS` 表和 `messages_zh_CN.properties`。`setLocale(Locale.SIMPLIFIED_CHINESE)` 找不到 `zh_CN` 包，父链落到基础包，取值不变。
- 第二级「基础包」的显式查找删掉，它是重复的。
- 基础包整个不在类路径上时，`get` 不再逐键告警，而是打一条 `error` 说明原因（带资源基名），每个进程只打一次，然后照旧返回键名。
  原来这种情况被 `DEFAULTS` 悄悄盖住，现在要让人看见。
- `AstMessages.selfCheck`：删掉 `DEFAULTS` ⇄ 基础包的断言和 `zh_CN` 包的三条断言；基础包 ⇄ 英文包键集一致、英文值非空、
  各批键清单齐落的断言保留。
- 检查（JUnit `AstMessagesTest`）：原有的两个用例改标记；新增两个——`zh_CN` 和基础包逐键取值相同；
  类加载器看不到资源包时返回键名、只打一条 `error`。为了能测「资源包缺失」，取包的类加载器收成一个包私有的静态字段。

### 3.5 门禁 `LogDirectWriteCheck`

`tools/LogDirectWriteCheck.java`，照 `RuntimeAssertCheck` 的样子写：扫 `src/org/swelement` 下除 `demo`、`agent` 之外的源码，
第一个 `selfCheck(` 或 `main(` 之前的产品代码里不得出现 `System.err`、`System.out`，也不得出现不带参数的 `printStackTrace()`。
注释和字符串字面量不算（`SourceScan.strip`）。用法和退出码与 `RuntimeAssertCheck` 相同。

唯一的豁免是 `AstLog` 自己的默认输出端：它必须写 `System.err`。豁免范围钉在 `core/AstLog.java` 里内部类 `StderrSink`
的类体；门禁找不着这个类声明（改名、挪位置）时报「豁免点失效」，不让豁免落空。（第一次扫真树时才发现这一点：
第一次扫真树时报的 75 处里，有 2 处在刚写好的 `AstLog.java` 里；把读 `System.err` 收进默认输出端之后，
剩下 73 处与取证一致。）

**分界收紧**（执行中发现）：三个静态门禁共用的 `tools/SourceScan.productCodeCut` 原来把「第一个 `selfCheck`/`main`
声明」当作产品代码的终点。`AstDialog` 的卡片内部类在文件中部重写了实例方法 `selfCheck()`，真正的测试入口
在五百行之后，中间的确认回调、关闭守卫都是产品代码，却落在分界之外。全库排查后把规则收紧为：分界只认
第一个**顶层**的 `selfCheck`/`main` 声明（方法体为空的不算，花括号分两行写的也不算），嵌套类型里的
`selfCheck()` 方法体按测试代码跳过。`RuntimeAssertCheck`、`LayerBoundaryCheck` 的扫描循环各加一句跳过，
两个门禁在新规则下仍是绿的。分界规则改坏了三个门禁会一起变瞎，所以它的回归用例内置在 `LogDirectWriteCheck`
里（九条，源码在内存里），每次运行先过用例再扫真树。评审补了两条用例，各带一处修正：左花括号写在签名
下一行的空方法体原先被当成非空（声明文字被算进了方法体）；Tab 缩进原先被当成顶层。

**盲区**（评审发现）：测试入口之后才定义的类型和方法不在扫描范围内。`PrintUtil` 的打印预览面板排在该文件的
`selfCheck()` 之后，里面渲染某页失败时的两行直写因此没被迁移，评审补上。随后把全库测试入口之后的代码清点
了一遍，产品直写只有这一处，其余是自检代码和基准工具的结果输出。盲区不靠位置规则解决（测试辅助方法和产品
内部类在源码上没有可靠的区分特征），约定新写的产品代码排在测试入口之前（规范 §12.4）。

进 `run-checks.bat`，排在 `RuntimeAssertCheck` 之后，总项数加一；`tools/quick-checks.py` 的静态门禁清单同步加上它。

### 3.6 文档

- 规范 §10：「迁移中」改成生效，写明行格式、阈值属性、编码规则。§11：四处同步改成两处，删「迁移中」那条。§12.4：静态门禁清单加上 `LogDirectWriteCheck`。
- 决策日志先记，再改规范正文。
- `CONTRIBUTING.md`、`docs/deep-dive/i18n.md`、`docs/deep-dive/theme.md`、`docs/deep-dive/listener-lifecycle.md`、
  `docs/deep-dive/selfcheck-system.md`、`docs/migration-guide.md`、`docs/framework/i18n.md`、`docs/components/modelstatus.md`：
  四处同步的说法、告警行的例子、缺键标记同步改。
- 源码注释 3 处、`messages.properties` 的文件头和历史注释里的「三包 + DEFAULTS 四源同步」、`setup-idea.bat` 的提示语。
- `CHANGELOG.md`：控制台输出的行格式变了，按行为变更记。

## 4. 影响面

- 新增 `AstLog`、`LogDirectWriteCheck`、`AstLogTest`；`AstMessages.java` 少掉约三千四百行，jar 里少一份 198 KB 的 properties。
- 42 个产品文件里的直写换成记录器调用（含盲区里的 `PrintUtil`）；3 个自检各改已有断言里的前缀，
  并在截获期间把日志编码钉成 UTF-8。
- `tools/SourceScan.java` 的产品代码分界收紧（§3.5），`RuntimeAssertCheck`、`LayerBoundaryCheck` 各加一句跳过；
  `AstDialog`、`AstSelect`、`AstKpiBoard`、`AstCollapse`、`AstNotification` 五个文件多露出一段产品代码，接受这三个门禁的扫描。
- 对外可见的变化：控制台上的库日志带上了级别和来源；英文 Windows 上中文不再变问号（编不了的字符是转义）；
  类路径上缺文案资源包时界面显示键名并有一条 `error`，不再是中文。
- 没有公共 API 的增减。`DEFAULTS` 是私有的。

## 5. 验证

- `AstLogTest`、`AstMessagesTest` 先红后绿。
- `LogDirectWriteCheck` 在迁移前跑是红的（报出全部直写点），迁移后绿；它内置的九条用例覆盖分界规则和豁免点。
- 迁移过的组件的自检在 JDK 8 加 `-Dfile.encoding=windows-1252` 下各跑一遍（模拟 CI 的英文 Windows runner）：
  三个截获后断言中文的自检先红后绿，其余全绿。
- 取证脚本重跑：产品代码里的直写归零；`demo` 包的 6 处演示输出还在。
- 全量门禁。
