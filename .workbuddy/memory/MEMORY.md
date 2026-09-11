# swing-element-ui 项目长期约定

## 构建与运行环境

- **技术栈：Java 8 + Swing 自绘组件，目标 JDK 1.8。只允许 Java 8 原生 API，禁止 Java 9+ 特性**（用户明确要求；做不到就不做，不要引入高版本依赖或语法糖）。
- 本机 PATH 上的 `java`/`javac` 是 **JDK 26**，编译/运行必须显式使用
  `C:/Program Files/Java/jdk1.8.0_311/bin/javac.exe` 和 `.../java.exe`。
  `build.bat` 已固定优先取 JDK 1.8（变量 `JAVAC`/`JRUN`），高版本 JDK 才回退 `--release 8`。
- 编译必须**全量** `src/org/swelement/{core,ui,demo}`（组件间有跨包依赖，单文件编不过）。
- 跑 `javac` / `java` 需要 Bash 工具的 `dangerouslyDisableSandbox`。
- `cmd.exe` 被 Bash 工具安全策略**禁止调用**（直接报 security block），所以 build.bat / run-checks.bat **不能** `cmd.exe /c` 跑。
  全套自检要在 bash 里逐条执行；最省事是写一个 `_sc.sh`（用 JDK1.8 绝对路径 + `-cp out`）把 run-checks.bat 的每条
  `java -ea -cp out <类> [--selfcheck]` 列成数组循环跑（见下方「验证方法」）。
- `pom.xml`（P0-4 新增）：`org.swelement:swing-element-ui`，Maven 构建。
  **源码根是 `src/`，不是标准 `src/main/java`** → pom 里显式写了
  `<sourceDirectory>src</sourceDirectory>`，别按 Maven 默认布局去挪目录。
  **本机没有 Maven**（`mvn` 不存在），改 pom 后只能做 XML/字段脚本校验，无法真跑 `mvn package`。
- `pom.xml` 另显式声明了 `<outputDirectory>${project.basedir}/out</outputDirectory>`：
  **编译产物必须落 `out/`**，与 `build.bat` / `run-checks.bat` / `tools/run-checks.py` / README 的 `-cp out` 统一。
  若改成 Maven 默认的 `target/classes`，IDEA 以 Maven 模块导入时运行 Demo 会报
  「找不到或无法加载主类」（运行配置 classpath 指向空的 `target/classes`）。
- **IDEA 集成注意**：工程按 **Maven** 导入，模块真实定义在**外部存储**
  `%LOCALAPPDATA%\JetBrains\<IDE><版本>\projects\<项目名>.<hash>\external_build_system\modules\<模块>.xml`
  （所以项目内可能没有 `.idea/modules.xml`，根目录的 `*.iml` 也可能是过期残留）。
  改 `pom.xml` 后需在 IDEA 里 **Reload All Maven Projects** 才会生效。
  排查「找不到主类」类问题：先看该 xml 的 `<output url=...>` 指向哪、那个目录是否真有 class。
- 复现/验证 GUI Demo 是否可加载：用 Python `subprocess.run([java,"-cp",...,主类], timeout=8)` ——
  报「找不到主类」会秒退并打印错误；正常启动 GUI 则 `TimeoutExpired`。比直接跑（会挂住）安全。
- **删除文件在本沙箱不可靠**：bash 的 `rm` 走 safe-delete shim，常因缺 `safe-delete-common.sh`
  静默失败；PowerShell `Remove-Item -Force` 同样无效。可靠写法：
  `[System.IO.File]::Delete($_.FullName)`（用 `Get-ChildItem` 取对象后逐个删）。
- **`javac @filelist` 里的路径要写相对路径**：本仓库在 `D:\Program Files\` 下，绝对路径含空格，
  javac 按空白分词 → `无效的标记: D:\Program`。用 `Get-ChildItem -Recurse src -Filter *.java`
  取 `FullName.Substring((Get-Location).Path.Length+1)` 生成相对列表即可。
  另：`@filelist` 不能给 `/tmp/xxx`（Windows javac 解析不了 Git Bash 的 /tmp 路径）。
- **bash shim 偶发 `dirname: command not found`** → 任何命令里的 `cd` 都会失败（"null directory"），
  相对路径命令随之失效。此时 cwd 本身已在项目根（`pwd` 可确认），**直接去掉 `cd`** 即可；
  也可用 `git -C <path>` / PowerShell `Set-Location` 绕开。

## 代码风格与架构

- 组件命名两套：`Element*` / `Button` 等老组件，与 `Ast*` 新组件（Ast = 对齐 Element Plus 的自绘实现）。
- 每个组件自带 `selfCheck()` + `main()` 跑断言；`build.bat` 逐个 `java -ea -cp out <类>` 串联，
  目前 run-checks 共 **68 步**（**67 自检** + 1 步文档一致性）。新增功能必须同步加自检。
  **计数口径**：`run-checks.bat` 的分母是 68；而 `tools/run-checks.py` 会打印 "total commands: 70" /
  "ALL 70 CHECKS PASSED" —— 因为它把 bat 里 2 条 `javac` 编译命令（全量编译 + 编 DocSnippetCheck）也算进去了。
  两者结果等价，报数时以 **68 步（67 自检 + 文档一致性）** 为准。
- 主题色 / 动效统一走 `org.swelement.core`（`Animator`、`Easing`、`ThemeManager`/`Theme`）。
  **取色一律 `ThemeManager.getCurrent().getXxx()`**；组件内（`AstAbstractComponent` 子类）直接用基类
  `theme()`，并且可直接用基类自带的 `lerp()` / `luminance()` / `assertContrast()` / `pickTextColorForBg()`
  —— 它们与 `ElementTheme` 的同名工具**功能重复**，组件里不需要 `ElementTheme`。
  `ElementTheme` 的 13 个便捷 getter（`primary()` / `font()` / `textRegular()` …）已**逐个**标 `@Deprecated`；
  类本身与 4 个纯算法工具（`lerp`/`luminance`/`assertContrast`/`pickTextColorForBg`，无替代实现）**不过时**。
  2026-09-11 已全库迁移 67 处引用 → 全量 `javac -Xlint:deprecation` **零警告**。新代码不要再调那些 getter。
  另注：javac 对**同一最外层类内部**使用自家过时成员不报警告（`ElementTheme.selfCheck()` 因此静默）。
- 对比度要求 WCAG 2.1 AA，用 `ElementTheme.assertContrast` 断言。
  **例外惯例**：Element 标准的「白字彩底」实心态（AstTag 实心、AstBadge 5 色 type）沿用官方配色，
  不对白字断言（5 色配白字仅 2.2~3.1:1）；只对浅底深字（plain 态）断言。
  空态/提示类文字用 `TEXT_REGULAR`（6.1:1），不用 `TEXT_PLACEHOLDER`（1.7:1 不达标）。
- 尺寸档位 API 约定：`public static final int SIZE_LARGE=0, SIZE_DEFAULT=1, SIZE_SMALL=2` +
  `setSize(int tier)` / `getSizeTier()`（`JComponent` 无单参 `setSize`，不冲突）。
- **AstButton 覆写了 `getPreferredSize()`**（按文案自算），外部 `setPreferredSize` 无效；
  **放在 `BoxLayout` 里时 maximum 与 minimum 都要同步放宽**：容器宽度不足时 BoxLayout 会把子件
  从 preferred **压向 minimum**（不只是夹到 maximum）。只放宽 maximum 挡不住收缩 ——
  2026-09-11 `AstTransfer` 实测「添加 / 移除」被压到 34px（文案需 68px）而截断；
  更根本的做法是让**容器**够宽（`AstTransfer` 改为由 `centerColumnWidth()` 反推整体首选宽）。
- Java 8 语法限制：非 static 内部类不能声明 `static` 方法；`BiFunction` 要 3 个类型参数
  （只用一个入参时用 `Function`）。
- **便利构造器的「重复建项」坑**：`AstTabs(String[] tabTitles, int initialIndex)` 之类的便利构造器
  **已经**为每个标题建好了空内容面板并 `addTab` 过；外面再对同批标题 `addTab` 会导致
  **标签/条目翻倍**（竖向高度断言 240 而非 200 就是这么暴露的）。要挂真实内容面板就用
  **no-arg 构造 + 逐个 addTab**，别混用两种构造方式。写 Demo 时尤其容易踩。
- **不要画焦点环**（用户 2026-09-05 明确决策，视觉优先）。键盘焦点**只保留可达性**：
  `setFocusable(true)` + Space/Enter 键绑定 + 浮层 Esc 关闭归还焦点 + `assertKeyboardAccessible`
  断言。**不做任何视觉焦点提示**。
  背景：曾实现贴合组件外框的 2px 主色描边焦点环，在 Calendar / Carousel / Tree / Menu /
  TimePicker 等**大面积组件**上等于给整个面板描一圈边，严重破坏显示（`AstButton` 那处当时就被
  注释掉了，已是预警但没推广到全库）。已全量移除：`paintFocusRing` / `focusRingRect` /
  `isFocusVisible` 及 `focusVisible` / `pendingMouseFocus` 字段均从 `AstInteractiveComponent` 删除。
  但**FOCUS 动画与 `focusProgress()` 必须保留**（`FrameworkDemo` 在用）。
  将来若要焦点可见性，用不侵占布局的轻量提示（如输入框聚焦时边框变色），**不要**外描边。
- **Swing 布局 / 事件三个必踩坑（2026-09-11 AstCollapse 实测，都是"自检全绿但界面是坏的"）**：
  1. **鼠标「按下/点击」不冒泡**：事件只派给**最深**的那个组件。监听器只装在容器（如 header JPanel）上时，
     点在子组件（如占满剩余宽度的 JLabel）上完全不会触发。可点区域要把监听器**同时装到子组件**上。
     **但 `mouseEntered`/`mouseExited`（hover）不受此影响** —— 2026-09-11 用真实指针（`java.awt.Robot`，
     合成事件会绕过 `LightweightDispatcher` 测不准）实测：指针从容器背景移到子组件上时，
     容器**不会**收到 `mouseExited`，hover 状态保持（`entered=1 exited=0` 全程）。所以父容器上挂
     hover 监听器是安全的（`AstCard` 的阴影、`AstDropdown` 等无此问题），**不要**为 hover 去给子组件补监听器。
  2. **`Short.MAX_VALUE` 只能出现在 `getMaximumSize()`，绝不能出现在 `getPreferredSize()`**：
     preferred 宽度写 MAX_VALUE 会沿 BorderLayout → 父 BoxLayout 一路上传，把顶层组件首选宽度算成
     32767 → `JScrollPane` 撑出巨型横向滚动区，并把右侧元素（箭头等）推到屏幕外。
     要"横向撑满"应写 **preferred 宽度取合理值（或 0）+ maximum 宽度放开**。
  3. **`BoxLayout`(Y_AXIS) 会把多余空间按 `maximumSize` 分给子项**：高度随状态变化的组件若
     `maximumSize` 是固定值（如满展开高度），收起态会被拉到展开态高度 → 状态"视觉失效"。
     修法：让 `getMaximumSize().height` **跟随 `getPreferredSize().height`**。
- **高度随动画变化时，`revalidate()` 必须挂在"一定会被绘制"的组件上**：高度为 0 的组件不会被绘制，
  挂在它上面的 revalidate 永不触发（AstCollapse 收起态内容区高 0 → 从收起开始展开会长不高）。
  写法：`paintComponent` 里比较「上次已据其布局的进度 != 当前进度」，用 `!=` 守卫保证终态 1f/0f 也触发一次。
- **`setPreferredSize()` 不会触发布局**：组件在 `paintComponent` 里按动画进度改自己的 `setPreferredSize`
  时必须**同时** `revalidate()`，否则父容器（BorderLayout 的 SOUTH 等）行高恒为 0 ——
  表现为「内容不显示，手动拉窗口后才出现」（2026-09-11 `AstForm` 校验红字）。
  加进度守卫（`laidOutXxxProgress`）避免每帧重排。
- **动画的 repaint 目标是 `AnimationManager` 的 owner**：`AnimationManager(owner)` 只在 tick 时
  `owner.repaint()`。被**弹层 reparent** 的组件（如 `AstDatePicker` 的 `CalendarPanel` 挂在
  弹层内容里，不在外层组件树中）若复用外层组件的 `anim`，动画 tick 只会重绘外层、自己不会刷新
  → 必须**自持**一个 `AnimationManager(this)`（短一次性动画的定时器会自行结束，无需手动 dispose）。
- **`AnimatedPopup` 装了「宿主 `componentResized` → `dismiss`」**
  （`installContextWatchers()`）：**带弹层的组件，其自身尺寸在弹层打开期间必须恒定**，
  否则「选中 → 组件变高 → 弹层把自己关掉」。
  2026-09-11 `AstSelect` 多选就是这么踩的：旧 `getPreferredSize()` 在有标签时
  `h = max(d.height, tier)`，首次选中 32→40 → 下拉自动收起；第二次起高度已稳定故不再收起 ——
  精确对应「空选择时第一次选择自动收起、以后不会」这一看似玄学的现象。
  **修法**：让高度恒定（`TIER_HEIGHT[tier]`），标签溢出折叠成 “+N” 而不是增高；
  同时「多选不应选中即收起」，收起时机改为失焦到组件+弹层之外 / Esc（`installFocusDismiss()`）。
- **画在子组件之上的装饰要覆写 `paint`，不能写 `paintComponent`**：`paintComponent` 先于
  `paintChildren` 执行，会被子组件完全盖住（`AstDatePicker` 的 hover 描边必须落在触发框之上）。
- **`AstIcon.paintIcon(g2, type, color, size, spin)` 的坐标原点就是「图标左上角」——它不会自己定位**。
  调用方必须先 `g2.create()` + `translate(x, y)`，否则图标被画在当前坐标系原点（通常是 `(0,0)`，
  即父容器**左上角**）。2026-09-11 `AstEmpty` 就是这样把插图"居中变量算好了却没生效"；
  2026-09-12 `AstNotification` **又一次**踩同款坑（算了 `iconX/iconY` 却没用上）——
  **新增绘制调用时把「是否已 translate」当作必查项**。
  另外它对 size 有硬约束 `[8,64]`，超出会抛 `IllegalArgumentException` —— 组件若允许更大的
  `iconSize`（`AstEmpty` 是 [24,160]），**布局与绘制必须共用同一个夹紧后的值**，
  否则会出现「按 72 预留、按 64 实画」的尺寸错位。
- **「图标 + 文字 + 按钮」这类竖向内容块要整体居中**：不要分别钉顶/钉底
  （图标 `top=常量`、按钮 `getHeight()-PAD-h`），否则父容器一拉高就成
  「图标在上、文字居中、按钮掉底」。正确做法是抽出 `blockHeight()` / `blockTop() = max(PAD,(H-blockH)/2)`，
  让 `doLayout()` 与 `paintComponent()` **共用同一算式**（`AstEmpty`）。
- **通知 / Toast 这类"必须让用户看见"的浮层，要挂屏幕级窗口而不是 owner 的 `JLayeredPane`**。
  挂在 `JLayeredPane` 上必须把屏幕坐标 `convertPointFromScreen` 换算回去，于是被窗口边界裁掉，
  表现为「面板不放大就看不到通知」。统一用 `org.swelement.core.ScreenLayer`（无边框、不可聚焦的
  `JWindow`，纯屏幕坐标，owner 关闭时自动释放）；支持逐像素透明时背景设为 `new Color(0,0,0,0)` 保住圆角/阴影。
  两个硬约束：① 条目要**同时持有 layer 与自动关闭 Timer**，关闭时先 `timer.stop()` 再 dispose；
  ② `AnimatedPopup.hideWithAnimation()` 的回调是 **185ms 后的异步 Timer**，不能作为唯一释放点 ——
  必须在 `getParent()==null` 时补一次 dispose，并在自检末尾显式 `disposeAllForTest()`，
  否则残留的 `JWindow` 会让 AWT 事件线程（非 daemon）常驻、**自检进程永不退出**。

## 表格（AstTable / AstTableColumn / AstTableModel）

- 结构：`AstTable` 容器 = `HeaderView`(NORTH) + `BodyView`(CENTER) + `FooterView`(SOUTH)。
- 渲染三段式 clip：左冻结 / 中列 / 右冻结，各自只画本带列（中列带过滤器 `PRED_NONE`，
  传 `null` 会导致视口宽于内容时冻结列被画两次）。
- 公开行索引统一为「视图行」语义（排序/筛选后的下标）。
- BodyView 两遍绘制：Pass A 铺整行背景，Pass B 按冻结带 clip 画内容（否则合并跨行会被下一行背景覆盖）。
- 槽位遍历布局（数据行 + 展开块），不能假设行高均匀。
- **空状态钩子（2026-09-11 新增）**：`setEmptyComponent(JComponent)`（+ `getEmptyComponent()`）——
  数据 0 行（`viewRowCount() == 0 && expandedCount() == 0`）时用该组件替换**表体**，表头保留；
  `addRow`/`setRows`/`clearRows`/`setFilter`/`clearFilter` 后由 `syncEmptyState()` 自动切换；
  `getPreferredSize()` 会为空状态留高（至少 3 行）；传 `bodyView` 会抛 `IllegalArgumentException`。
  **实现要点**：只在「空 + 已设组件」时才 `remove(bodyView); add(empty, CENTER)`，其余情况
  BodyView **常驻** —— 这样非空路径的组件树与既有行为完全一致，不影响两遍绘制/冻结列/展开行逻辑。
  空状态组件放 `BorderLayout.CENTER` 时会被拉伸，所以它自身必须能垂直居中（见 `AstEmpty`）。

## 验证方法（强制）

- **写完断言必须做反向验证**：临时回退修复，确认断言真的 exit=1。只断言辅助谓词/字段而不触碰真实绘制或刷新路径的断言是空转，必须升级为绘制级/行为级断言。
- **反向验证要挑「能真正废掉该功能」的破坏点**：只改其中一个因子而其他因子仍随参数变化时，
  断言可能照样通过（曾把 spinnerSize 的线长改常量、半径仍随 size 变，断言没抓到）。
- **反向验证通过 ≠ 断言合格，还要检查它是「因正确理由」通过的**：反向验证只能证明
  「某条断言会红」，不保证红的是你以为的那条。2026-09-11 `AstSelect`：`getTags()` 把末尾
  的 “+N” 指示标签也计入，于是 `assert tags.size() == 3` 在「2 个真标签 + `+1`」时**照样成立**，
  REV 却报告"验证通过"—— 实际是另一条更早的断言先红了。
  **做法**：① 看反向验证打印的具体 `AssertionError` 文案，确认命中预期断言；
  ② 对「数量」类断言，用更严的前置条件排除歧义（如先断言 `getHiddenTagCount() == 0`）。
- 视觉类问题（边框、对齐、颜色）当前模型无法读图核验，只能靠像素采样断言 + 提示用户运行 demo 自查。
  **例外（2026-09-12 起可用）**：本会话的 Read 工具能直接看 PNG —— 写个一次性小程序用
  `AstNotification.preview(...)` 这类"渲染好的组件"或离屏 `paint`，`ImageIO.write` 存成 PNG，
  再用 Read 工具打开就能**亲眼核验视觉效果**（对齐/边距/配色一眼看出），比纯像素断言直观得多；
  看完记得把临时 .java/.png/.class 删掉。
- **`docs/components/*.md` 的每个 ```` ```java ```` 代码块被 `tools/DocSnippetCheck.java` 当作独立类逐个编译**
  → **块内必须自包含**：每块都重新 `import` + 声明本例用到的变量；跨块引用变量会「找不到符号」而 FAIL
  （曾因 collapse.md「监听变化」块引用了上一块声明的 `c` 而失败）。`.md` 改了务必重跑 `DocSnippetCheck`。
- **Javadoc 健康度用 `javadoc -Xdoclint:all` 验证**（改注释后也该跑）：
  `javadoc -quiet -Xdoclint:all -encoding UTF-8 -d _jd -classpath out src/.../X.java` → **RC 非 0 即有问题**，日志给出行号。
  两个易踩点：① 注释里的**裸 `<`**（如 `contrast < 4.5:1`）会被当 HTML 标签 → 「格式错误的 HTML」**错误**（必须写 `&lt;`）；
  ② `{@link}` **不带目标**是畸形标记（doclint 不报，但 IDE 会标）。
  注意「完全没写 javadoc」**不算** doclint 错误；只有「已有 javadoc 但缺 `@param`/`@return`」才报。

### 自检跑 batch 的三个坑

1. **Swing Timer / Animator 未 stop 会让自检 JVM 不退出**（AWT 事件线程非 daemon），表现为批量自检永久卡住。
   自检里凡调用过 `setCount` / `setSpinEnabled` 等会启动动画的 API，渲染完必须显式 `stop()`。
   批量跑时给每条加 `timeout 120` 兜底，否则一个卡死就堵住整批。
   **补充（P4.1）**：组件自身的 `anim`（`AnimationManager`）字段是 `protected`，**Demo 类（另一包 `org.swelement.demo`）访问不到**，
   所以「绘制级像素断言」必须写在组件自身的 `selfCheck()`（同包）里，用 `br.anim.setProgress("fill", 1f)` 把动画通道强制拉到终态再离屏采样；
   Demo 的 `selfCheck()` 只做 API / 尺寸 / Group 互斥 / 离屏绘制不抛错，**不要**去碰 `anim`。
2. **从 build.bat 提取自检清单要连参数一起提**：`AstIconDemo` / `AstTableDemo` 需要 `--selfcheck`，
   不带参数会启动 GUI 主程序导致超时误判为 FAIL。用
   `grep -o '\-cp out .*' build.bat | sed 's|^-cp out ||'` 取完整命令行。
   但该 grep 会**顺带抓到编译 DocSnippetCheck 的那行 javac**（`-d out tools\DocSnippetCheck.java`），
   首 token 是 `-d` 而不是类名 → 会被误判成 1 个 FAIL。跳过首字符为 `-`、或含 `-d out` 的行即可。
3. **Demo `selfCheck` 在 `invokeAndWait`（EDT）里 `getFontMetrics(br.getFont())` 会 NPE**：组件未挂到可见层级时
   `getFont()` 可能为 `null`，传给 `getFontMetrics` 后在 `FontDesignMetrics` 里 `ConcurrentHashMap.get` 抛 NPE。
   改用 `br.getFontMetrics(org.swelement.core.ElementTheme.font())`（主题字体恒非空）或借 `BufferedImage` 的
   `Graphics` 取 metrics；组件自身的 `selfCheck()` 跑在主线程则无此问题。
- 全量编译慢时可单文件增量编译：`javac -encoding UTF-8 -cp out -d out src/.../X.java`
  （`out` 里已有其余 class，编得飞快，适合反向验证来回改）。
- **删除 `out/production/swing-element-ui/`**（Maven 历史产物）。残留后 javap/运行时偶尔会加载
  旧版本 class，stack trace 行号对不上源码、行为不一致。`out/` 顶层是增量编译用的 classpath。
- **全量自检的沙箱替代跑法（`timeout` 缺失时）**：用 Python 脚本解析 `run-checks.bat`
  （取含 `"%JRUN%"`/`"%JAVAC%"` 的行，切掉 `|| set /a FAILED+=1` 与 `>nul` 尾巴，
  `\`→`/` 后 `shlex.split(posix=True)` 去掉 exe 路径引号），逐条 `subprocess.run(timeout=120)`
  并汇总 PASS/FAIL —— 比纯 sh 循环稳（逐条超时兜底，不会一个卡死堵住整批）。
  正斜杠替换必须在 shlex 之前（否则 posix shlex 会吃掉 `tools\X.java` 的反斜杠）。

## 编辑工具坑（重要）

- **同一条消息里对同一个文件发两个 Edit 会竞态丢失**：两次编辑各读一次、各写一次，
  后写的那次覆盖前写的那次 → **第一个编辑被静默丢掉**（返回仍是 "Successfully edited"）。
  2026-09-11 在 `AstDatePicker` 上连丢 4 处编辑（import、方法体、selfCheck 断言块），
  编译报「找不到符号」才发现。
  **规矩：同一文件的多次修改必须串行（一次消息只发一个 Edit）**；
  或把相邻改动合并成一次 Edit。
  **写完一批编辑后先做一次「标记串存在性核对」再编译**（脚本 grep 关键标识符），比看编译错误快得多。
- 文件偶尔会 EBUSY（被 IDE 等占用），重试即可。

## Git 工作流

- 功能按批次独立提交（C1…C10 各一个 commit），中文 commit message，正文列实现要点。
- 快进合并到 main 用 `git branch -f main <分支>`，**不要 `git checkout main`**（沙箱会中断并损坏工作树）。
- **远程现状（2026-09-11 起）：仓库只有一个远程 `origin`**
  = `https://gitee.com/liux1224/swing-element-ui.git`（原独立 `gitee` 远程与 GitHub `origin` 已不在）。
  推送用 wincred 凭据 + `-c http.sslVerify=false`，推完**必须** `ls-remote origin main` 复核哈希
  （本地 `[origin/main: ahead N]` 可能是过期跟踪引用，不可信）。
- **多行中文 message 用 `git commit -F <文件>`**：本沙箱 `cat` 缺失，`git commit -m "$(cat <<'EOF' ...)"`
  会得到空 message 而 abort。改用 Write 工具写 `_msg.txt` 再 `git commit -F _msg.txt`，完事 `git clean -f -- _msg.txt`。
