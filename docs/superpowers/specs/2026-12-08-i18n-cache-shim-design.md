# i18n 资源包缓存键垫片（决策日志其六的收口）

- **日期**：2026-12-08
- **状态**：评估结论 = 修（方案当时已记录：私有类加载器垫片）
- **关联**：决策日志 2026-12-08 条目其六；`AstMessages`

## 1. 隐患

`ResourceBundle` 的缓存键只含（包名、语言、类加载器），不含 `Control`（JDK 8 源码 `CacheKey.equals`
核对过）。应用若抢在库之前用默认 API 读过本库的文案包——`ResourceBundle.getBundle("org.swelement.resources.messages", …)`
不带 `Control`，用的又是加载库的同一个类加载器——JDK 8 上默认 `Control` 按 ISO-8859-1 解码的那份基础包
进了缓存；`AstMessages` 的 UTF-8 `Control` 之后按同一个键查找会命中它，界面上的中文变成乱码。

**实证**：批次二 · 4 期间（2026-12-08），`AstMessagesTest` 新增的键集用例用默认 `getBundle` 读了一次
基础包，同 JVM 里既有的「没有语言包的 locale 回落基础包」用例随即变红（取值成了 `ä¿¡æ¯`）。
这个事故本身就是该隐患的确定性复现。

**波及面**：JDK 8 专属。Java 9 起 JEP 226 把 properties 包的默认编码改成 UTF-8，默认 `Control`
读出来的就是对的。但库承诺 JDK 8 可用，隐患要在库侧收口。

## 2. 修法

`AstMessages.loader` 的默认值从「真实类加载器」换成一个私有垫片（匿名子类，父委托到真实加载器）：

```java
static volatile ClassLoader loader = defaultLoader();   // 工厂见 AstMessages：垫片 + 降级
```

缓存键按类加载器的**同一性**区分：垫片的键与应用的键不同，应用先污染的条目永远命中不到库的查找；
垫片父委托取资源，打包形态（目录、jar）都不受影响。`ResourceBundle` 的缓存对垫片那份的生命周期
管理照旧（软引用），垫片本身是单个静态实例，无泄漏面。

不改的：`loader` 仍是包私有的检查接缝（两个既有用例换加载器演练「资源包缺失」「加载停在半路」，
保存/恢复的写法不受默认值影响）；`AstMessages` 自检里两处带显式 `UTF8_CONTROL` 的键集比对走的是
调用方加载器，只比对键集和英文值非空，编码串味不影响其结论，不动（存量自检冻结）。

## 3. 检查（TDD）

`AstMessagesTest` 增一个用例，起独立 JVM 跑探针 `CachePoisonProbe`（`AstLogTest` 的探针同款）：
探针先用两参 `getBundle(BUNDLE_BASE, Locale.ROOT)`（默认 `Control`、应用加载器）污染缓存，再
`setLocale(Locale.JAPANESE)`（无 ja 包，父链落基础包）后取 `get("common.title.info")`，按结果打印
`RESULT=CLEAN` / `RESULT=POISONED`（纯 ASCII），用例断言 `CLEAN`。演示必须放独立 JVM：基础包的
缓存槽（包名 + ROOT + 加载器）全语言共享、先到先得，套件里其他用例会先把干净的装进同一个槽，
同 JVM 的污染调用命中已有条目、等于没污染（第一版就这么写，空过一次才改成探针）。垫片同时覆写
`getResourceAsStream` 直接委托真实加载器（宿主的流级覆写不失效），创建受 SecurityManager 限制时
告警降级。

- 修复前 JDK 8 上红（`RESULT=POISONED`）；JDK 9 及以后无论修不修都绿（默认编码已是 UTF-8），用例注释写明。
- 修复后三份 JDK（8u311、8u514、26）全绿。

## 4. 兼容性

无公共 API 变更，无行为变更（正常路径取值逐字节不变）。防御性修复，CHANGELOG 记 `fix` 不记行为变更。
