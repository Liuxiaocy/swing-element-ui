# mac 批 1：ElementMacTheme 双主题 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 新增 ElementMacTheme/ElementMacDarkTheme 双主题（macOS 系统色 + mac 密度排版 + isMacStyle 标记），四主题幂等注册，Demo 可切换。

**Architecture:** Theme 接口新增 `default boolean isMacStyle()`；两个新主题类全量实现 Theme（结构照抄 ElementLightTheme/ElementDarkTheme）；ThemeManager.ensureDefaultTheme 幂等注册四主题；Demo 主题选择入口加 mac 两项。

**Tech Stack:** Java 8、零依赖；自检 `java -ea`；全量 `python tools/run-checks.py`。

**Spec:** `docs/superpowers/specs/2026-09-13-macos-style-design.md`（§1 决策、§2.1-2.3 规范）

## Global Constraints

- Java 8；零依赖；公开 API 只增（Theme 加 default 方法不破坏 MockTheme 等实现）。
- 现有 ElementLight/Dark 的 token 与断言零改动；mac 色板按下表逐字使用。
- 编译 `"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -encoding UTF-8 -d out @out/sources.txt`（新文件后重新生成 sources.txt）；自检 `"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out <类>`；全量 `python tools/run-checks.py`。
- 提交中文 Conventional Commits，每 Task 一提交。

### mac 色板表（逐字使用）

**ElementMacTheme（name="element-mac"，isMacStyle=true，isDark=false）**
- PRIMARY `#007AFF`、SUCCESS `#34C759`、WARNING `#FF9500`、DANGER `#FF3B30`、INFO `#8E8E93`
- TEXT_PRIMARY `new Color(0,0,0,217)`（label 85%）、TEXT_REGULAR `new Color(0,0,0,166)`（65%）、TEXT_SECONDARY `new Color(0,0,0,140)`（55%）、TEXT_PLACEHOLDER `new Color(0,0,0,90)`（35%）、TEXT_DISABLED `new Color(0,0,0,77)`（30%）
- BORDER_BASE `new Color(60,60,67,74)`（29%）、BORDER_LIGHT `new Color(60,60,67,46)`（18%）、BORDER_LIGHTER `new Color(60,60,67,31)`（12%）
- FILL_BLANK `#FFFFFF`（卡片）、FILL_BASE `#F5F5F7`（窗口底）、FILL_LIGHT `#E5E5EA`
- FONT_SMALL 11 / FONT_BASE 13 / FONT_LARGE 15（LARGE 用 Font.BOLD，其余 PLAIN，family "Microsoft YaHei"）
- RADIUS Small 6 / Base 6 / Large 12

**ElementMacDarkTheme（name="element-mac-dark"，isMacStyle=true，isDark=true）**
- PRIMARY `#0A84FF`、SUCCESS `#30D158`、WARNING `#FF9F0A`、DANGER `#FF453A`、INFO `#98989D`
- TEXT_PRIMARY `new Color(255,255,255,217)`、TEXT_REGULAR `new Color(255,255,255,166)`、TEXT_SECONDARY `new Color(255,255,255,140)`、TEXT_PLACEHOLDER `new Color(255,255,255,90)`、TEXT_DISABLED `new Color(255,255,255,77)`
- BORDER_BASE `new Color(255,255,255,31)`（12%）、BORDER_LIGHT `new Color(255,255,255,23)`（9%）、BORDER_LIGHTER `new Color(255,255,255,15)`（6%）
- FILL_BLANK `#282828`（面板）、FILL_BASE `#1E1E1E`（窗口底）、FILL_LIGHT `#353537`
- 字体/圆角同 light 版。

---

### Task 1: Theme.isMacStyle default 方法

- Modify: `src/org/swelement/core/theme/Theme.java`（isDark 方法旁）
- [ ] Step 1: 在 isDark() 后追加 `/** 是否 mac 风格（组件据此微调绘制：交通灯、细线关闭、密度）。 */ default boolean isMacStyle() { return false; }`
- [ ] Step 2: 编译 + `java -ea` 跑 ThemeManager/ElementLightTheme（default 方法零破坏）→ OK
- [ ] Step 3: 提交 `feat(theme): Theme 新增 isMacStyle 标记（Task 1/6）`

### Task 2: ElementMacTheme（light）

- Create: `src/org/swelement/core/theme/ElementMacTheme.java`
- [ ] Step 1: 全量实现 Theme（结构照抄 ElementLightTheme：常量 + getter + selfCheck）。selfCheck：全部 token 值断言 + 对比度矩阵（textPrimary/textRegular/textSecondary × fillBlank/fillBase/fillLight/hoverSurface(fillBlank)/pressSurface(fillBlank) ≥4.5:1，placeholder/disabled 与 ElementLightTheme 同口径）+ `isMacStyle()` 为 true 断言 + hoverSurface/pressSurface 契约断言（同 Phase C 模式）。
- [ ] Step 2: 编译 → `java -ea -cp out org.swelement.core.theme.ElementMacTheme` OK
- [ ] Step 3: 提交 `feat(theme): ElementMacTheme macOS 浅色主题（Task 2/6）`

### Task 3: ElementMacDarkTheme（dark）

- Create: `src/org/swelement/core/theme/ElementMacDarkTheme.java`（结构同 Task 2，色板用 dark 表，isDark=true）
- [ ] Step 1-3: 实现与自检（对比度矩阵同理；textSecondary 最薄点若 <4.5 提亮色值并记录，规则同 Phase C dark）→ 提交 `feat(theme): ElementMacDarkTheme macOS 深色主题（Task 3/6）`

### Task 4: ThemeManager 四主题注册 + selfCheck 适配

- Modify: `src/org/swelement/core/theme/ThemeManager.java`
- [ ] Step 1: `ensureDefaultTheme()` 改为幂等注册 element-light/element-dark/element-mac/element-mac-dark 四主题（按名字判重）；selfCheck 受影响用例同步适配（ensureDefaultTheme 后 themes.size()==4、四个名字断言、setCurrent 往返）——**断言只增不弱化**。
- [ ] Step 2: 编译 → ThemeManager/ElementLightTheme/ElementDarkTheme/两个 mac 主题自检全 OK
- [ ] Step 3: 提交 `feat(theme): ThemeManager 幂等注册四主题（Task 4/6）`

### Task 5: Demo 切换入口 + run-checks

- Modify: Demo 主题切换处（实现者 grep FrameworkDemo/Demo 中 "element-dark"/主题切换 UI 定位；若无现成选择 UI 则在 FrameworkDemo 工具栏加 JComboBox 列出 ThemeManager.getAvailableThemes()）+ `run-checks.bat` 加两行（AnimationClock 行后：ElementMacTheme、ElementMacDarkTheme）
- [ ] Step 1: Demo 加 mac 两项切换入口；run-checks.bat 加两行（标号同步 76→78）
- [ ] Step 2: 全量 `python tools/run-checks.py` → 78/78；BenchRunner theme.switch 场景从此出数（`java -cp out org.swelement.framework.BenchRunner` 记录数字进报告）
- [ ] Step 3: 提交 `feat(demo): Demo 支持 mac 主题切换，run-checks 纳入 mac 主题自检（Task 5/6）`

### Task 6: 全量回归终验

- [ ] Step 1: 重新生成 sources.txt → 编译 → `python tools/run-checks.py` 78/78
- [ ] Step 2: 报告（无提交则注明）

## Self-Review 记录

- Spec 覆盖：批 1 范围（§5 表批 1 行）全落地：双主题/isMacStyle/注册/Demo 切换/BenchRunner 生效。
- 一致性：isMacStyle 在 T1 定义、T2/T3 消费；色板表逐字。
- 风险：ThemeManager.selfCheck 适配只增不弱化；若组件 selfCheck 有假设单主题/固定色值的断言在全量回归中失败，属预期跨组件影响——停下报告，不得改组件断言。
