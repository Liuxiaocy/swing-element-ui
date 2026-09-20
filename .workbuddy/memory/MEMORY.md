# swing-element-ui 项目长期约定

## 构建与运行环境

- **Java 8 原生**（用户硬性要求，禁止 Java 9+ API/语法）。PATH 上的 java/javac 是 JDK 26，
  必须用绝对路径 `C:/Program Files/Java/jdk1.8.0_311/bin/javac.exe` / `java.exe`（build.bat 已固定）。
- 编译必须**全量** `src/org/swelement/{core,ui,demo}`（跨包依赖）。跑 javac/java 需 Bash 工具
  `dangerouslyDisableSandbox`。`cmd.exe` 被安全策略禁止 → .bat 不能跑，在 bash 逐条执行。
- pom.xml：`<sourceDirectory>src</sourceDirectory>`（非标准布局，别挪目录）、
  `<outputDirectory>${basedir}/out</outputDirectory>`（产物必须落 `out/`，改成 target/classes 会导致
  IDEA 运行配置报「找不到主类」）。本机无 mvn，只能做 XML 校验。改 pom 后 IDEA 需 Reload Maven Projects。
- `javac @filelist` 用**相对路径**（仓库在 `D:\Program Files\` 含空格，绝对路径会被分词报错）；
  也不能给 `/tmp/xxx`（Windows javac 不认 Git Bash 路径）。
- 沙箱里删文件用 `[System.IO.File]::Delete(...)`（rm / Remove-Item 常静默失败）。
- bash shim 偶发 `dirname: command not found` → 命令里去掉 `cd`（cwd 已在项目根）。
- 验证 GUI 类能否加载：Python `subprocess.run([java,...], timeout=8)`，秒退报错=失败，TimeoutExpired=正常启动。
- **工作树常被用户并发编辑**：验证结论是「快照」。出现幻影 javac 报错 / 自检偶发 FAIL 时，先重编译再复跑一次
  再下结论（曾误判 AstPieChart 回归，实为用户改到一半）。
- 写「回退-验证」补丁脚本时，Python `io.open` **必须二进制读写**（或读也带 `newline=''`）：
  文本模式读会把 CRLF 折叠成 `\n`，写回后整文件换行符被改，污染 diff（git 会刷一片 LF→CRLF 警告）。
- 单文件增量 `javac -cp out -d out X.java` 在 `out/` 陈旧时会报「找不到符号」→ 先全量编译再增量。
  全量编译后可用 `javap -cp out <类>` 确认新方法真的进了 class。

## 代码风格与架构

- 两套组件：老 `Element*` 与新 `Ast*`（对齐 Element Plus 自绘）。每组件自带 `selfCheck()`+`main()`；
  run-checks 共 **68 步**（67 自检 + 1 文档一致性；tools/run-checks.py 报 70 是含 2 条 javac）。
- **取色一律 `theme()`（AstAbstractComponent 基类）/ `ThemeManager.getCurrent().getXxx()`**；
  基类自带 `lerp/luminance/assertContrast/pickTextColorForBg`。`ElementTheme` 的 13 个便捷 getter 已
  @Deprecated（类本身和 4 个算法工具不过时），新代码不要再调。
- 对比度 WCAG AA：`assertContrast` 断言。**例外**：白字彩底实心态（AstTag 实心、AstBadge）沿用官方配色
  不断言；空态/提示文字用 TEXT_REGULAR 不用 TEXT_PLACEHOLDER（1.7:1 不达标）。
- 尺寸档位：`SIZE_LARGE=0/DEFAULT=1/SMALL=2` + `setSize(int)`/`getSizeTier()`。
- **不画焦点环**（用户 2026-09-05 决策，视觉优先）：只保留 `setFocusable(true)`+键绑定+Esc 归还焦点+
  `assertKeyboardAccessible`；FOCUS 动画/`focusProgress()` 保留（FrameworkDemo 在用）。
- AstButton 覆写 getPreferredSize，外部 setPreferredSize 无效；BoxLayout 中 min/max 要同步放宽，
  更根本是让容器够宽（AstTransfer 教训）。
- 便利构造器坑：`AstTabs(String[],int)` 已建好空内容面板，再 addTab 会翻倍 → 用 no-arg + 逐个 addTab。

## Swing 布局/绘制必踩坑（自检全绿但界面坏）

1. 鼠标按下/点击**不冒泡**（只派给最深组件）→ 可点容器要把监听器也装到子组件；但 hover
   （mouseEntered/Exited）不受影响，父容器挂 hover 安全。
2. `Short.MAX_VALUE` 只能出现在 getMaximumSize，绝不能进 getPreferredSize（会一路上传撑出 32767 宽）。
3. BoxLayout(Y_AXIS) 按 maximumSize 分多余空间 → 高度随状态变的组件让 `getMaximumSize().height`
   跟随 `getPreferredSize().height`。
4. 动画改高度要 revalidate，且必须挂在「一定会被绘制」的组件上（高 0 不绘制）；paintComponent 里
   用「上次布局进度 != 当前进度」守卫。`setPreferredSize()` 不触发布局，要同时 revalidate()。
5. AnimationManager 只 repaint owner → 被弹层 reparent 的组件须自持 `AnimationManager(this)`。
6. AnimatedPopup 装了「宿主 resize → dismiss」→ 带弹层组件尺寸在弹层打开期间必须恒定
   （AstSelect 多选高度恒定 TIER_HEIGHT，溢出折叠「+N」；多选收起改失焦/Esc）。
7. 画在子组件之上的装饰覆写 `paint` 而非 `paintComponent`（后者会被子组件盖住）。
8. `AstIcon.paintIcon` 原点是图标左上角，**必须先 translate(x,y)**；size 硬约束 [8,64]，
   布局与绘制共用同一夹紧值（AstEmpty/AstNotification 各踩一次）。
9. 竖向内容块（图标+文字+按钮）整体居中：`blockTop()=max(PAD,(H-blockH)/2)`，doLayout 与 paint 共用算式。
10. 通知/Toast 挂 `ScreenLayer`（屏幕级 JWindow），别挂 owner 的 JLayeredPane（会被窗口边界裁掉）；
    条目同时持有 layer 与 Timer，关闭先 stop timer 再 dispose；自检末尾 `disposeAllForTest()` 防 JVM 不退出。

## 表格（AstTable）

容器 = HeaderView(NORTH)+BodyView(CENTER)+FooterView(SOUTH)；三段 clip（左冻结/中/右冻结，中列过滤器
PRED_NONE 不能传 null）；公开行索引=视图行；BodyView 两遍绘制（A 铺行背景 B 画内容）；槽位遍历布局
（行高不均）。空状态钩子 `setEmptyComponent`：0 行时替换表体（表头保留），其余情况 BodyView 常驻。

## 验证方法（强制）

- **断言必须反向验证**：回退修复确认 exit=1；破坏点要能真正废掉功能；看 AssertionError 文案确认命中
  预期断言（数量类断言先加更严前置条件排除歧义，如 `getHiddenTagCount()==0`）。
- 视觉核验：Read 工具能看 PNG —— 离屏 paint 存 PNG 后亲眼核验，比像素断言直观；用完删临时文件。
- `docs/components/*.md` 的 java 代码块被 DocSnippetCheck 当独立类编译 → 每块自包含 import+变量声明。
- Javadoc 用 `javadoc -Xdoclint:all` 验证；裸 `<` 要写 `&lt;`。
- 自检 JVM 不退出 = Swing Timer/Animator 未 stop；批量跑逐条 timeout 120（tools/run-checks.py 已封装）。
- Demo（另一包）访问不到组件 protected `anim` → 绘制级像素断言只能写在组件自身 selfCheck()；
  Demo selfCheck 里 `getFont()` 可能 null → 用 `ElementTheme.font()` 取 metrics。
- 增量编译 `javac -encoding UTF-8 -cp out -d out src/.../X.java`。确认无 `out/production/` 残留。

## Git 工作流

- 批次独立提交，中文 message，多行用 `git commit -F _msg.txt`（沙箱 heredoc 会得到空 message）。
- 快进合并用 `git branch -f main <分支>`，**禁止 `git checkout main`**（沙箱中断会损坏工作树）。
- 唯一远程 origin = gitee.com/liux1224/swing-element-ui.git；推送 `wincred + -c http.sslVerify=false`，
  推完 `ls-remote origin main` 复核哈希。
