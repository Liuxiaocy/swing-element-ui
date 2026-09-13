# mac 批 2：核心组件 mac 化 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development. Steps use checkbox syntax.

**Goal:** 核心组件在 `isMacStyle()` 时呈现 macOS 形态：交通灯关闭、28px 紧凑密度、6px 圆角、细线关闭按钮；现有 Element 主题零变化。

**Architecture:** 新组件 `MacTrafficLights`（三色圆点，per-lamp 回调，hover 显符号）；五个核心组件读 `theme().isMacStyle()` 分支调整尺寸/圆角/关闭件；AstCloseButton 增 mac 样式分支。分支判定统一走 `ThemeManager.getCurrent().isMacStyle()`（组件内已有 `theme()` 的用 `theme().isMacStyle()`）。

**Tech Stack/Spec:** 同批 1 管线；Spec §2.2/§2.5/§2.6。

## Global Constraints

- Element 主题（isMacStyle=false）路径**逐像素零变化**——所有分支默认走原代码路径。
- mac 分支参数：控件高 28px（Dialog/Notification 头部除外）、按钮/输入圆角 6、水平内边距 12、弹层圆角 12（已在主题 radiusLarge）。
- 每个组件 selfCheck 增 mac 分支断言（setCurrent("element-mac") → 断言 mac 尺寸/形态 → 切回）；既有断言保留。
- 公开 API 只增；Java 8；EDT；编译/自检/全量管线同批 1。

### Task 1: MacTrafficLights 组件（含 selfCheck + main）

- Create: `src/org/swelement/ui/MacTrafficLights.java`
- 契约：`MacTrafficLights()` 默认红黄绿三灯（直径 12、间距 8）；`setLampVisible(Lamp, boolean)`、`setLampAction(Lamp, Runnable)`（Lamp 枚举 RED/YELLOW/GREEN）；默认 hover 显语义符号（RED=×、YELLOW=−、GREEN=对角双箭头可简化为 ⤢ 或 ＋，实现者定并 javadoc）；非 hover 灯为各色实心；`getPreferredSize()` 按可见灯计算。灰点模式：`setInactiveGray(boolean)`——非 hover 时三灯灰（macOS 非聚焦窗口风格），默认 false。
- selfCheck：三灯绘制尺寸断言、回调触发断言（直接调 mouse 事件或包私有点击入口）、灰点模式断言、可见性开关断言。
- 提交 `feat(ui): MacTrafficLights 交通灯组件（mac 批 2 Task 1）`

### Task 2: AstDialog / AstNotification 接入交通灯

- Modify: `AstDialog.java`、`AstNotification.java`
- 契约：isMacStyle 时 Dialog 标题栏右侧关闭按钮替换为 MacTrafficLights（RED=关闭走既有 close 路径；YELLOW/GREEN 默认隐藏可配）；Notification 头部用交通灯（RED=关闭既有路径；YELLOW/GREEN 默认隐藏）。非 mac 路径零变化。
- selfCheck：mac 下头部存在交通灯组件、RED 回调触发既有关闭；非 mac 下无交通灯。
- 提交 `feat(ui): Dialog/Notification 接入交通灯（mac 批 2 Task 2）`

### Task 3: AstButton / AstInput / AstSelect mac 密度 + AstCloseButton mac 化

- Modify: `AstButton.java`、`AstInput.java`（含 TextArea 同步）、`AstSelect.java`、`AstCloseButton.java`
- 契约：isMacStyle 时高 28（覆盖既有 tier 尺寸）、圆角 6、按钮水平 padding 12、按钮按下 scale 0.97（paint 变换，hit 区不变）；AstCloseButton mac 分支：× 线宽 1.5→1.2、hover 圆形灰底 `rgba(0,0,0,0.08)`。
- selfCheck：mac 下 preferred 高度==28、圆角值、CloseButton mac 分支颜色；切回后原断言全绿。
- 提交 `feat(ui): Button/Input/Select/CloseButton mac 密度与样式（mac 批 2 Task 3）`

### Task 4: 全量回归 + 截图

- 重新生成 sources → 编译 → `python tools/run-checks.py` 78/78 → DocScreenshotGen 对 Button/Input/Dialog/Notification 出 mac 主题截图（命令见 tools/，落 docs/screenshots/mac/）。
- 提交（如有截图/bat 漂移）。

## Self-Review

- Spec 覆盖批 2 全部；零像素回退由"非 mac 路径零变化"约束 + 既有断言守护。
- 风险：Dialog/Notification 内部结构未知——实现者读源码适配，交通灯接入点以"替换既有关闭件"为准；若结构使接入需改共享核心，BLOCKED 报告。
