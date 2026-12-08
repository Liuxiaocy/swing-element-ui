# 构造失败不留孤儿监听器：基类提供 failConstruction

- **日期**：2026-12-08
- **状态**：已确认（用户 2026-12-08 裁定开始后续任务；本文随代码一起交付）
- **关联**：规范 §7（生命周期）、§8.2（弱引用只用于进程级注册表）、§9.2（null 与异常）、§12.1（检查放在哪里）；
  决策日志「构造失败不留孤儿监听器（2026-12-08）」；`test/java/org/swelement/framework/AstAbstractComponentTest.java`（改写）
- **范围**：`AstAbstractComponent` 及其子类的构造器，加一组 JUnit 普查。异常类型和消息都不变，只有两处例外（§3.4）。

## 1. 背景

`AstAbstractComponent` 的构造器先向两个进程级注册表登记自己（`ThemeManager.addThemeChangeListener(this)`、
`AstMessages.addLocaleChangeListener(this)`），然后才跑子类的构造体。子类构造器做参数校验、抛
`IllegalArgumentException` 的时候，这个构造了一半的对象已经留在两张表里：主题或语言一切换，广播照样送到它
手上，而它的字段还没初始化完，`ThemeManager` 的广播循环为此逐个兜底并打一行
`[ThemeManager] theme listener … threw: …`（B7 加的类名，注释里叫它「半构造僵尸」）。对象要等到被回收才出表。

2026-12-07 冒烟分诊时碰到三个这样的组件（`AstSplit`、`AstChecklistCard`、`AstIqcCard`），当时的处理是给它们的
主题、语言回调加判空守卫。守卫治的是症状：每加一个带校验的组件，都得有人记得给它的回调加守卫，
漏了不会有人发现。

## 2. 现状取证（2026-12-08）

用编译器自己的语法树接口解析五个包的全部源码（不是正则），再用一个一次性的运行期普查把每个带参公共构造器
拿坏实参真调一遍，两边对照。

- 132 个类直接或间接继承 `AstAbstractComponent`，共 193 个公共构造器（另有 4 个私有构造器）。
- 公共构造器体里直接写的 `throw` 共 88 处：全部是 `IllegalArgumentException`，全部只有一个参数（消息），全部
  直接写在构造器体里，没有一处藏在 lambda、匿名类或局部类里。分布在 47 个文件，`ui` 包 69 处、`composite`
  包 19 处。私有构造器里没有 `throw`。
- **只扫构造器体不够。** 把「构造器 → 同类方法」的调用链也跟上，还有 38 处 `throw` 能从公共构造器走到
  （18 个类）。第一版设计只看了构造器体，漏了这一类；是运行期普查把它查出来的。
- 异常不来自本类校验的构造器有 3 个：`AstSelect(String[])`、`AstTabs(String[], int)` 对 `null` 数组抛
  `NullPointerException`（缺显式校验），`AstTextArea(String, int, int)` 把负数交给 `JTextArea` 构造器、抛的是
  Swing 的 `IllegalArgumentException`。
- 普查的实参也有讲究。只做「整组实参都坏」时，一次就抛在第一个校验上，第二个参数以后的校验路径根本没走到；
  改成「其余参数取基准值、逐个参数单独放坏」之后，`AstQrCode` 的超容量路径才露出来；给字符串参数加一种
  「ASCII 之外」的坏值之后，`AstBarcode` 才露出来。
- 不用改的例外：异常在 `this(…)` 的实参表达式里抛出时（`AstIcon(int, Color, int)` 的 `typeOf(type)`、
  `AstImage(Icon, int, int)` 的 `iconToImage(icon)`），基类构造器还没跑，对象还没登记。
- 两张注册表都是 `WeakListenerList`，`snapshot()` 返回活监听器，可以按同一性做前后对比。

## 3. 设计

### 3.1 基类提供两个 `failConstruction`

```java
protected final IllegalArgumentException failConstruction(String message) {
    ThemeManager.removeThemeChangeListener(this);
    org.swelement.framework.util.AstMessages.removeLocaleChangeListener(this);
    return new IllegalArgumentException(message);
}

protected final RuntimeException failConstruction(RuntimeException e) {
    ThemeManager.removeThemeChangeListener(this);
    org.swelement.framework.util.AstMessages.removeLocaleChangeListener(this);
    return e;
}
```

几条取舍：

- **返回异常，不在方法里直接抛。** 调用点必须保持 `throw …` 的形状，编译器才知道后面的代码不会执行
  （字段赋值、流程分析都和原来一样）。写成 `failConstruction(message);` 的话，后面的代码照样会跑。
- **不调用 `dispose()`。** `dispose()` 会调子类的钩子 `onDispose()`，而此时子类的字段还没初始化完。
  只注销两个监听就够：基类构造器在登记之前只建了组件自己的 `AnimationManager`，它不在任何全局表里。
- **第二个重载原样抛出。** 类型、消息、栈轨迹都和原来一样，对外可见的差别只有「不再留在注册表里」。

### 3.2 直接写在构造器里的校验：88 处改写

`throw new IllegalArgumentException(message)` → `throw failConstruction(message)`。校验条件、异常类型、消息
一字不动；校验位置靠后的（先建了子组件再校验的，如 `AstAutoComplete`）也照改，对象反正要被丢弃。

用脚本按语法树给出的位置逐处替换，替换前核对那一处确实是 `throw new IllegalArgumentException(`。原先断成两行的
两处调用（`AstDeviceMonitorView`、`AstKpiBoard`）替换后一行放得下，顺手并回一行。

### 3.3 校验写在别的方法里：调用处包一层

构造器把参数原样交给会校验的 setter 或辅助方法时，调用处写成：

```java
try {
    setItems0(items);
} catch (RuntimeException e) {
    throw failConstruction(e);
}
```

不把校验抄一份到构造器里：两份规则会漂移，setter 那份才是权威。也不在 setter 里用 `failConstruction`——
构造完成之后调用 setter 失败，把一个活着的组件摘出注册表是错的。

| 文件 | 构造器 | 异常抛自 |
| --- | --- | --- |
| `ui/AstBreadcrumb.java` | `AstBreadcrumb(List<String>)` | 私有 `setItems0` |
| `ui/AstBulletChart.java` | `AstBulletChart(BulletRow...)` | `setRows` |
| `ui/AstCalendarHeatmap.java` | `AstCalendarHeatmap(CalendarHeatmapData, ColorScale)` | `setData`、`setColorScale` |
| `ui/AstHeatmap.java` | `AstHeatmap(HeatmapData, ColorScale)` | `setData`、`setColorScale` |
| `ui/AstPageHeader.java` | `AstPageHeader(String)` | `setContent` |
| `ui/AstQrCode.java` | `AstQrCode(String, EcLevel)` | `encode`（超容量；单参构造器经 `this(…)` 走到这里） |
| `ui/AstSteps.java` | `AstSteps(List<String>)` | 私有 `setSteps0` |
| `ui/AstTable.java` | `AstTable(AstTableColumn[])`、`AstTable(Column[])` | `AstTableModel` 的构造器（含 `null` 元素） |
| `ui/AstTransfer.java` | `AstTransfer(List<Item>)` | 静态 `assembleItems` |
| `ui/AstTreeSelect.java` | `AstTreeSelect(Node)` | `setTree` |
| `ui/AstBarcode.java` | `AstBarcode(String)` | `encode`（文本超出 ASCII 0..126，例如中文） |
| `composite/AstFilterBar.java` | `AstFilterBar(FilterFieldSpec...)` | `createControl`（默认值与类型不符等） |

共 13 个构造器、12 个文件。除 `AstFilterBar` 之外都是普查报出来的（`AstQrCode(String)` 也被报了，它经 `this(…)`
走到同一个构造器，改一处就够）。`AstFilterBar` 是顺着结构化结果补上的：普查的坏实参够不着它——需要一个
类型与默认值不符的规格对象——但路径是真的。

### 3.4 缺显式校验：补上

| 构造器 | 改法 | 对外可见的差别 |
| --- | --- | --- |
| `AstSelect(String[])` | 开头加 `if (labels == null) throw failConstruction("labels must not be null");` | `null` 时从 `NullPointerException` 变成 `IllegalArgumentException` |
| `AstTabs(String[], int)` | `this()` 之后加 `if (tabTitles == null) throw failConstruction("tabTitles must not be null");` | 同上 |
| `AstTextArea(String, int, int)` | 开头加 `rows < 0`、`columns < 0` 两个检查，消息沿用 `"rows: " + rows`、`"columns: " + columns` | 无：原来抛的就是 Swing 的 `IllegalArgumentException`，消息相同 |

前两处是规范 §9.2 早就要求的写法（必填参数为 `null` 抛 `IllegalArgumentException`、消息带参数名），按「行为变更」
单列进 CHANGELOG。`AstTextArea` 不用 §3.3 的包法：要包的是一个带匿名子类的 17 行语句，抄两条 Swing 自己的
检查更清楚，消息也保持一致。

### 3.5 检查：构造器普查（JUnit，规范 §12.1）

改写 `test/java/org/swelement/framework/AstAbstractComponentTest.java`。原来里面是三个针对 `AstSplit`、
`AstChecklistCard`、`AstIqcCard` 的用例（2026-12-07）：构造失败后切主题、切语言，断言没有告警行。治根之后这三个
构造器不再留孤儿，那三个用例不管守卫在不在都会过，留着会误导；普查把这三个构造器都调到了。所以整个文件换成
下面两个测试。三个组件回调里的判空守卫保留：它们是兜底，成本是三行。

**最小复现** `rejectedConstructionUnregistersBothListeners`：一个探针类，基类登记了监听、子类构造体抛出。
探针在抛出前把自己存进一个静态字段（强引用，半成品不会被回收，查表不受 GC 影响）。先构造一个成功的做对照：
两张表里都有它，`dispose()` 之后都没有；再构造一个失败的，按同一性查两张表，都不许有。

**普查** `noDescendantConstructorLeaksAListener`：

- 从基类所在的位置出发，列出 `org.swelement` 下的各个包，枚举包里的全部类（含内部类），取 `AstAbstractComponent`
  的具体后代。包是列目录列出来的，不是写死的名单，以后多一个装组件的包，普查自动跟上。不依赖组件目录：
  目录只收 `ui`、`composite` 两层的组件，漏掉 `framework` 里的后代。
- 对每个带参的公共构造器，实参组合依次是：整组取基准值；三组整组都坏（`null` 或零值、空值、无效值）；
  再逐个参数单独放坏、其余取基准值（字符串参数另加超长、非 ASCII 两种）。基准值本身被拒绝的构造器，逐个放坏的部分
  不做——没有基准。
- 每次调用在 EDT 上做，另起线程限时等着；构造成功的当场 `dispose()`。超时和「构造成功、`dispose()` 却抛了」
  各自是一个单独的结果类型，不靠字符串去认，也不和构造失败混在一起。
- 构造器抛了异常：两张表里「调用前没有、现在有、并且属于被构造的那个类」的对象，算泄漏。只认被构造的类，
  是因为构造器在校验之前先建好的子组件是成品，留在表里无害。按同一性比，不受回收影响；半成品若恰好在抛出
  和查表之间被回收会漏报，但不会误报。
- 超时按失败报告；断言「触发过抛出的调用数大于零」，否则这个检查什么都没查。

读注册表用反射：`ThemeManager.listeners`、`AstMessages.localeListeners` 是私有静态字段，调它们的
`snapshot()`、`contains()`。字段改名时测试会直接报 `NoSuchFieldException`，不会静默空过。

普查的边界有三条，写明白免得高估它：

- 只看主题、语言这两张表。构造器往别的进程级注册表登记之后再抛的，不在范围内。
- 只钉「有没有留在表里」，不钉异常的类型和消息。
- 坏实参只有上面这几种。类型是业务对象（`FilterFieldSpec`、`BulletRow`）的参数，普查只能给 `null`，
  要一个合法对象才触发的校验路径够不着，所以 §3.3 的 `AstFilterBar` 是顺着结构化结果补的。

### 3.6 规范

§9.2「null 与异常」加一条，写明两种写法和 `this(…)` 实参表达式这个例外。决策日志先记，再改正文。

## 4. 影响面

- 基类多两个方法；88 处 `throw` 改写分布在 47 个文件，另有 15 个文件是手写改动（13 个构造器包一层、3 个构造器补校验），
  两部分有重叠。产品的异常类型、消息、校验条件只有 §3.4 表里的两处变了。
- 行为变更：构造失败的组件从「留在注册表里直到被回收」变成「当场出表」；`new AstSelect(null)`、
  `new AstTabs(null, 0)` 抛 `IllegalArgumentException` 而不是 `NullPointerException`。
- 规范 §9.4 要求触碰超过 3000 行的大文件时顺手抽一个内聚类。这次改到了其中四个：`AstTable`、`AstSelect`、
  `AstIcon`、`AstTree`。本项是逐行的机械替换，一次铺开近六十个源文件，没有夹带重构，留给单独的批次。

## 5. 验证

- 普查测试先红后绿。红灯数字见计划文档的执行记录。
- 改写之后重跑结构化普查：公共构造器体里的 `throw new IllegalArgumentException` 降为零。
- 全量门禁。
