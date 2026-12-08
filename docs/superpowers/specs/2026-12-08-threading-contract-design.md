# 全局切换的线程契约（批次二 · 5）设计

- **日期**：2026-12-08
- **状态**：范围已在路线图里裁定（`2026-12-07-standards-revision-and-remediation-design.md` §5 批次二第 5 项），本文是开工前的细化
- **关联**：规范 §6.2（现为「迁移中」）；决策日志 2026-12-08 条

## 1. 背景

三个进程级切换入口现在没有任何线程处理（2026-12-08 取证）。

| 入口 | 现状 |
| --- | --- |
| `ThemeManager.setCurrent(String)` | `themes`（`LinkedHashMap`）和 `current` 都不是 `volatile`、没有同步；`ThemeTransition.crossFade` 在有可见窗口时**在调用线程上**给每个窗口截图、往组件树里加覆盖层，然后同步广播 |
| `ThemeManager.setDensity(Density)` | `density` 不是 `volatile`；置位后直接广播 |
| `AstMessages.setLocale(Locale)` | 先发布新语言、再清缓存；并发的 `get` 在临界区里加载的旧语言包，会在清缓存之后写回去 |

监听器那一侧：43 处产品类重写了 `onThemeUpdated`/`onLocaleUpdated`，都是在回调里直接改 Swing 子组件或重建子树。
广播跑在哪个线程上，这些改动就跑在哪个线程上。

调用点：`ThemeManager.setCurrent(` 430 处，运行期 7 处（演示页的按钮回调 5 处、`UiRenderTool` 2 处），其余在自检和测试里；
`setDensity(` 12 处，运行期 1 处；`AstMessages.setLocale(` 56 处，运行期 1 处（演示页的静态初始化块）。
运行期的调用要么在 EDT 上，要么没有窗口显示，今天都没有出事。出事的路径是应用自己的代码：
有窗口显示时在后台线程切主题或语言，监听器就在非 EDT 上改组件。

## 2. 契约

三个入口走同一条规则。

| 调用线程 | 有没有窗口正在显示 | 行为 |
| --- | --- | --- |
| EDT | 不论 | 同步执行，与现在完全一样 |
| 不是 EDT | 没有（离屏自检、报表导出、渲染工具） | 在调用线程上同步执行，与现在完全一样 |
| 不是 EDT | 有 | 整个切换投递到 EDT，调用立即返回；这是违规调用，告警一次 |

- **「有窗口正在显示」**：`Window.getWindows()` 里有 `isShowing()` 的窗口。任何 `Window` 都算，不限 `RootPaneContainer`——
  工具提示、吐司这类弹层里也有组件在监听。无头环境没有窗口，走第二行。
- **参数校验留在调用线程上做**：`null`、未注册的主题照旧抛 `IllegalArgumentException`，调用方接得到。
  「与当前值相同则不切换」的判断和旧值的捕获挪进真正执行切换的那一段：连续提交两次切换时不会用到过期的快照。
- **投递之后的读取拿到的还是旧值**，直到 EDT 执行到它。需要「切完再继续」的调用方，自己用 `invokeAndWait` 把切换放到 EDT 上。
- **投递到 EDT 的那一段抛了 `RuntimeException`**：记一条 `error`（带入口名和异常）。没有调用方可以接，不能让它悄悄丢掉。
- **告警**：每个入口每个进程一次，行格式
  `[WARN] GlobalSwitch: <入口> was called off the EDT while windows are showing (thread <线程名> at <调用帧>); the switch is posted to the EDT and completes later`。
  来源名是 `GlobalSwitch`，不会落进门禁对 `[WARN] AstMessages: …` 缺键告警的判定。
- **读取**：`ThemeManager.getCurrent`、`getDensity`、`AstMessages.get`、`getLocale` 可以在任意线程调用，读到的一定是
  某一次完整切换之前或之后的值。

没有选另外两种做法：

- 后台线程用 `invokeAndWait` 等到切换完成：调用方持着 EDT 需要的锁时会死锁（`PrintUtil`、`UiRenderTool` 的注释里
  都记着这类教训），路线图定的也是异步。
- 只把广播投递到 EDT、状态在调用线程上先改：切换做到一半时新主题已经在生效而组件还是旧的，比「稍后才生效」更难查。

## 3. 改动

### 3.1 新增 `org.swelement.core.GlobalSwitch`

零依赖。`run(String entry, Runnable switcher)` 按上面的三条路径分发。「有没有窗口正在显示」收成一个包私有的静态字段
`windowsShowing`，检查不开窗口，换一个可控的判定来演练第三条路径（与 `AstMessages.loader` 同一个做法）。

### 3.2 `ThemeManager`

- `themes` 改成 `Collections.synchronizedMap`；`registerTheme`、`ensureDefaultTheme` 加 `synchronized`；
  `getAvailableThemes` 在 `synchronized (themes)` 里拷贝。`getCurrent` 首访时的懒注册因此是幂等的。
- `current`、`density` 加 `volatile`，`getCurrent` 用局部变量承接。
- `setCurrent`、`setDensity` 经 `GlobalSwitch.run`。类内的 `selfCheck` 在主线程上跑、没有窗口，走的是同步路径，不用动。

### 3.3 `ThemeTransition`

`active` 加 `volatile`。截图只在 EDT 上做：不在 EDT 上就不截图，直接执行切换——截图要画活着的组件树、
往里加覆盖层。这是在「判定时没有窗口、判定之后窗口冒出来」的空隙上加的一道保险。

### 3.4 `AstMessages`

- `setLocale` 经 `GlobalSwitch.run`；清缓存和发布新语言在 `synchronized (AstMessages.class)` 里一起做，先清后发布。
- `get` 的懒加载：加载完发现语言已经变了，这一份不缓存，按新语言重载。

### 3.5 门禁

`tools/run-checks.py`：自检的输出里出现 `GlobalSwitch: ` 的行就判失败，与缺键告警同一个口径。
合法的演练（故意从后台线程切换）自己接住 `System.err`。

### 3.6 检查（JUnit，不开窗口）

- `GlobalSwitchTest`：三条路径、告警一次且带调用位置、投递后抛异常留痕。
- `ThemeManagerTest`：`setCurrent`、`setDensity` 在「有窗口显示」的演练下投递、否则同步；校验留在调用线程。
- `AstMessagesTest` 增两个：`setLocale` 同样的两条路径；一次在切换之前开始的语言包加载，不会盖住切换之后的新语言
  （用 `loader` 接缝让加载停在半路，确定性地复现旧代码的写回）。

### 3.7 自检

主线程上切换、当时有窗口显示、之后立刻断言的自检会红。门禁会把它们点名出来（告警行带调用帧），
逐处把「切换 + 断言」包进 `invokeAndWait`，断言本身不动。取证时看到的候选有 `AstProgressOverlay`、`AstFormDialog`、
`AstMasterDetailView`、`AstShellPage`，以门禁的输出为准。

## 4. 兼容性

- 没有公共 API 的增减。新增的 `GlobalSwitch` 是库内部用的公共类，应用不必调用。
- **行为变更**：有窗口显示时从后台线程切换主题、密度、语言，从「在调用线程上同步切换，监听器跑在非 EDT 上」
  变成「投递到 EDT、稍后生效、告警一次」。写进 CHANGELOG。

## 5. 顺带发现，本批不修

- 基类的 `onThemeUpdated` 默认只 `repaint()`，`ThemeManager.setDensity` 和 `Density` 的类注释却写着
  「组件默认钩 revalidate+repaint 后按新梯重排」。改密度之后已上屏的组件会不会重排，值得单独查。
- `AstAbstractComponent.addNotify` 的补发只看主题和语言，不跟踪密度。

## 6. 验证

- JUnit 先红后绿，JDK 8 的两个小版本和 JDK 26 各跑一遍。
- 突变检查：三条路径各一个、告警去重、`get` 的写回守卫、截图的 EDT 判断。
- 全量门禁；自检点名的各处改到绿。
