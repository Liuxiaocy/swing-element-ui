# M2 组件建设路线图（progress ledger）
- 2026-09-22 demo 收敛：T0 档位收尾（dda8c36）+ T1 断言审计迁移两批 300 条净损失 0（d582830/bd42b5a）+ T4 47 demo 退役与脚本收编（run-checks 145→121，README/CHANGELOG 同步）；T2/T3（展示矩阵/示例代码）转后续增强

> 需求来源：2026-09-05 用户批量提出的新组件 + 现有组件增强 + 补齐 Demo/文档。
> 工作约定（沿用 P0 阶段）：每个组件 `extends` 合适基类、实现 `selfCheck()`、提供 `main` 入口；
> 增强/新增后必须 JDK 1.8 全量编译 + 自检通过；新组件/新 Demo 同步接入 `build.bat` 与 `run-checks.bat`；
> 新组件补 `docs/components/*.md`，并在 `README.md` 的 Demo 列表登记。
> 复用优先级：弹层 → `AnimatedPopup`；选中 chip → `AstTag`；通知 → 复用 `AstMessage` 的 `ToastCard` + `GlassPane`；图标 → `AstIcon.Type`。

## 阶段 1 — 全新组件（零现有依赖，最独立）✅ 完成（2026-09-05）
- [x] P1.1 `AstEmpty` 空状态：`AstDisplayComponent` 子类；支持自定义 Icon / AstIcon 类型 / 内置默认插图 + 描述 + 可选操作按钮（`setAction`）；`selfCheck`（离屏绘制 + 默认插图像素断言）+ `AstEmptyDemo --selfcheck` + `docs/components/empty.md`（含 3 张截图）。
- [x] P1.2 `AstNotification` 通知：复用 `AstMessage`/`AnimatedPopup`（TOOL 层，不响应外部点击）；四角位置（TOP/BOTTOM × RIGHT/LEFT）、四类型、标题+描述、× 手动关闭、默认 4.5s 自动关闭、同位置堆叠与补位；`preview()` 供截图；`selfCheck`（堆叠/离屏绘制）+ `AstNotificationDemo --selfcheck` + `docs/components/notification.md`（含 2 张截图）。
- 已接入 `build.bat`（2 项组件自检 + 2 项 demo --selfcheck）与 `run-checks.bat`（2 项组件自检，总数 51→53 组件、文档 52→54）；README Demo 列表已登记。

## 阶段 2 — 选择器类增强
- [x] P2.1 `AstInput`：① 输入建议（激活即列 / 输入后匹配，基于 `AnimatedPopup`）② 最大长度限制 + 尾部字数统计 ③ 复合型（前缀/后缀元素：标签或按钮）；`selfCheck`（过滤/选择/弹层显示+点击/最大长度截断/删除不被拦截/前后缀布局）；`docs/components/input.md` 已更新覆盖新 API。
- [x] P2.2 `AstSelect`：基础多选用 `AstTag` 展示已选项 —— 原手绘 `JLabel`（`"label  ×"` 文本拼 ×）换成真正的 `AstTag`（INFO + light，可关闭）。点按分层靠 AWT 事件重定向天然实现，无额外命中测试：点 × → 落在 `AstCloseButton`（自带监听器）→ 只移除该项不展开下拉；点标签主体 → AstTag 自身无鼠标监听器，事件上溯 `tagsPanel` → 展开下拉。档位联动 `{DEFAULT, SMALL, SMALL}`、`setEnabled` 联动标签禁用。顺带修 `AstTag` 缺陷：挂载前被禁用的标签，`addNotify()` 才创建的 × 漏掉禁用态（禁用多选会出现可点的 ×）。`selfCheck` 新增 6 项（标签数/文案顺序/可关闭结构/档位高度递减/禁用联动/点 × 后 formValue 与剩余标签数）；`SelectDemo` 新增「多选」面板（含禁用多选）；`docs/components/select.md` 补标签交互表 + 方法表补 `setSize`/`setEnabled`/`getFormValue`/`setFormValue`。
- [x] P2.3 `AstTimePicker`：固定时间范围（选开始时间后，结束时间备选项按范围禁用/置灰）—— `setRangeMode(true)` 区间模式；弹层左右并排起始/结束两块面板，结束侧按整时间戳严格比较级联置灰 ≤ 开始的备选项且不可点选；`setTimeRange`/`getTimeRange` 取值；禁用项静音灰渲染（WCAG 豁免不做 AA 断言）。`docs/components/timepicker.md` 随本项补完（覆盖 P5.2 timepicker 文档缺口）。selfCheck 新增区间 round-trip / 顺序异常 / 弹层 6 JList+2 TimePanel / 结束侧禁用项不可选断言；单模式与区间弹层块均补 `finally` dispose 兜底。
- [x] P2.4 `AstDatePicker`：日期范围选择（起止两个面板/联动高亮）—— `setRangeMode(true)` 区间模式；弹层左右并排两块日历（左=起始月，右=起始月+1）各自独立翻月；点击-点击选取（end<start 自动交换、再点开启新一轮）；联动高亮三档（端点实心 PRIMARY 白字跳过 AA / 区间内部 `lerp(WHITE,PRIMARY,0.10)` 底纹做 AA / 今日仅描边）；start 选定后 hover 预览 `[start,hover]`；`setDateRange`/`getDateRange`（非区间抛 `IllegalStateException`，null 抛 `IllegalArgumentException`）；`getFormValue` 区间形如 `start~end`；禁用/其他月静音灰豁免对比度。selfCheck 新增区间 round-trip / 自动交换 / form value / 点击-点击+第三轮重置 / `inRange`·`isEndpoint` 行为断言 / 弹层含 2 个 CalendarPanel / 左面板离屏绘制；单模式与区间弹层均补 `finally` dispose 兜底。`docs/components/datepicker.md` 随本项补完（覆盖 P5.2 datepicker 文档缺口）。

## 阶段 3 — 导航 / 步骤 / 时间线增强
- [x] P3.1 `AstMenu`：侧栏竖向菜单模式 —— `setMode(int)`（`MODE_HORIZONTAL`/`MODE_VERTICAL` 常量）+ `getMode`/`isVertical`/`setSidebarWidth`（默认 200）；布局改为模式感知（水平左→右底条、竖向上→下左竖条指示，entryExtent 按朝向返回宽/行高）；鼠标命中 x/y 分支统一走 `entryIndexAt`；子菜单水平向下、竖向向**右**弹出；方向键 ↑/↓（竖向）/←/→（水平）移动 active 并 clamp 不回绕；`selfCheck` 新增竖向 preferredSize(200,n*40)、离屏绘制、行命中、方向键 clamp、`setMode`/`setSidebarWidth` 非法值断言。新增 `AstMenuDemo`（水平+竖向展示 + `--selfcheck`），接入 `build.bat`/`run-checks.bat` 与 README Demo 列表。menu.md 补竖向示例与属性/方法表。
- [x] P3.2 `AstTabs`：侧栏竖向标签模式 —— `setMode(int)`（`MODE_HORIZONTAL`/`MODE_VERTICAL` 常量）+ `getMode`/`isVertical`/`setSidebarWidth`（默认 200，`≤0` 抛 `IllegalArgumentException`）；内容区 inset 模式感知（水平 `EmptyBorder(HEADER_H,0,0,0)`、竖向 `EmptyBorder(0,sidebarWidth,0,0)`，竖向内容移到右侧）；命中测试统一走 `tabIndexAt(px,py)`（水平按 x 遍历 y≤HEADER_H、竖向按行 `py/ROW_H` 且 x≤sidebarWidth）；指示条竖向走新增的 `indY/indH` 通道（左侧 2px PRIMARY 竖条），水平保持 `indX/indW` 底部横条；`getPreferredSize` 竖向 `(sidebarWidth+280, max(n*ROW_H,200))`；方向键 ↑/↓（竖向）/←/→（水平）移动 selected 并 clamp 不回绕（走 `moveActive`，`setFocusable(true)` 无焦点环）。`selfCheck` 新增竖向 preferredSize、行命中/越界、方向键 clamp、可聚焦、非法参数断言；反向验证（`tabIndexAt` 竖向分支改 `return -1`）得到真实 `AssertionError: vertical row1 hit, got -1`，还原后 exit=0。新增 `AstTabsDemo`（水平+竖向展示 + `--selfcheck`；修掉「构造器建空面板 + 再 addTab」导致标签翻倍的坑），接入 `build.bat`/`run-checks.bat`/README。tabs.md 补竖向示例与 `mode`/`sidebarWidth` 属性、`setMode`/`getMode`/`isVertical`/`setSidebarWidth` 方法。
- [x] P3.3 `AstSteps`：横向步骤条 / 含状态步骤条 / 带图标步骤条 / 简洁风格步骤条 —— 新增 `Status{WAIT,PROCESS,FINISH,ERROR,SUCCESS}` 枚举与 `setStepStatus(idx,s)`/`getStepStatus`（传 null 清空）；`resolveStatus(i)` 显式 status **覆盖** `current` 推导（未设则 `i<current→FINISH`、`i==current→PROCESS`、`i>current→WAIT`）；`setStepIcon(idx, AstIcon.Type)` 用 `AstIcon.paintIcon` 画图标替代序号/对勾（图标优先）；`setSimple(boolean)` 简洁风格：节点退化为彩色小圆点（PROCESS 略大）、连线 1px 细线、不画数字/对勾/图标，横竖双向生效且 `getPreferredSize` 变紧凑（横向 24 vs 52）。渲染重构为状态驱动（`paintFullNode`/`paintSimpleDot`），ERROR 用 `theme().getDanger()` 填充+白叉，连线是否"已完成"改用 `resolveStatus(i)` 判定以尊重 status 覆盖。`selfCheck` 新增：五态推导与覆盖、清空回落、越界抛异常、图标读写、simple 高度更小、五态×横竖离屏绘制 + 图标 + 简洁风格绘制；反向验证（让 `resolveStatus` 忽略显式 status）得真实 `AssertionError: explicit ERROR must override derived FINISH`，还原后 exit=0。新增 `AstStepsDemo`（基础/含状态/带图标/简洁四组 + `--selfcheck`），接入 `build.bat`/`run-checks.bat`（60 项）/README；新建 `docs/components/steps.md`（覆盖 P5.2 steps 文档缺口）。
- [x] P3.4 `AstTimeline`：带图标的时间线（`Item` 支持 `AstIcon.Type`）—— `Item` 新增 `public final AstIcon.Type icon` 字段 + `getIcon()`，新增两个带图标构造器 `Item(ts,title,type,icon)` 与 `Item(ts,title,desc,type,icon)`；原 3/4 参构造器内部传 `icon=null`，**不破坏任何现有调用**（字段保持 final 不可变）。渲染：设了图标的节点放大到 `ICON_NODE_D=20`（类型色圆底 + 内部 16px 白色图标，复用 `AstIcon.paintIcon` + `g2.create()/translate`），未设图标仍为 12px 实心圆点（混合列表按项各自判定）。白色图标属「白字彩底实心态」，按惯例不做 AA 断言。自检新增：四种构造器 icon 读写与默认值、**绘制级**像素断言（距节点中心水平 8px 处——在 12px 圆点外、20px 图标圆内，带图标项应为类型色不透明、无图标项不应被类型色填充）；反向验证（节点渲染忽略 icon）得真实 `AssertionError: icon node opaque, alpha=0`，还原后 exit=0。新增 `AstTimelineDemo`（基础 + 混合带图标两组 + `--selfcheck`），接入 `build.bat`/`run-checks.bat`（61 项）/README；新建 `docs/components/timeline.md`（覆盖 P5.2 timeline 文档缺口）。

## 阶段 4 — 表单控件增强
- [x] P4.1 `AstRadio` 按钮样式（`setButtonStyle(true)`）
- [x] P4.2 `AstCheckbox` 按钮样式（`setButtonStyle(true)`）

## 阶段 5 — 补齐 Demo 与文档
- [x] P5.1 补齐 Demo（共 8 个，已全部完成；Menu/Tabs/Input/Select/Radio/Checkbox/Tag 已有 Demo 不重复）
  - [x] `AstEmptyDemo`（已存在，build.bat 接入）
  - [x] `AstNotificationDemo`（已存在，build.bat 接入）
  - [x] `StepsDemo`（已存在，run-checks.bat 接入）
  - [x] `TimelineDemo`（已存在，run-checks.bat 接入）
  - [x] `BreadcrumbDemo`（本批新建 + breadcrumb.md + 接入 build/run-checks/README；run-checks 现 61 步）
  - [x] `CollapseDemo`（本批新建 + collapse.md + 接入 build/run-checks/README；run-checks 现 62 步）
  - [x] `TimePickerDemo`（本批新建；timepicker.md 已存在 + 接入 build/run-checks/README；run-checks 现 63 步）
  - [x] `DatePickerDemo`（本批新建；datepicker.md 已存在 + 接入 build/run-checks/README；run-checks 现 64 步）
- [x] P5.2 补文档页（语句型示例必须可编译，无截图则不写图片链接）
  - [x] `empty` `notification` `steps` `timeline` `timepicker` `datepicker`（各阶段已建）
  - [x] `breadcrumb`（本批新建）
  - [x] `collapse`（本批新建）
- [x] P5.3 全部条目接入 `build.bat` + `run-checks.bat`；`README.md` Demo 列表同步
  - [x] `BreadcrumbDemo` 已接入 build/run-checks/README
  - [x] `CollapseDemo` 已接入 build/run-checks/README
  - [x] `TimePickerDemo` 已接入 build/run-checks/README
  - [x] `DatePickerDemo` 已接入 build/run-checks/README
  - [x] `AstEmptyDemo`/`AstNotificationDemo`/`AstIconDemo`/`AstTableDemo` 已补入 run-checks.bat（原仅 build.bat）；run-checks 现 68 步（67 自检 + 文档一致性）

## 阶段 6 — 全量验证 ✅ 完成（2026-09-11）
- [x] 全量 self-check（数量随新增自增）+ `DocSnippetCheck` 全绿；`out/` 编译零错误。
  - run-checks 共 **68 步**（67 自检 + 文档一致性）**全部 PASS**；全量 JDK 8 编译 RC=0；`DocSnippetCheck OK（28 篇文档）`。
  - 沙箱无法跑 `run-checks.bat`（禁 `cmd.exe`、无 `timeout`）→ 新增 `tools/run-checks.py` 等价运行器
    （解析 bat 逐条执行、每条 120s 超时兜底，支持 `--limit N` 冒烟）。

## 阶段 7 — P0-5 主题体系统一收尾（`ElementTheme` 迁移）✅ 完成（2026-09-11）
- [x] 全库迁移 `ElementTheme.<便捷getter>()`（13 个）→ `ThemeManager.getCurrent().getXxx()`：
      **10 个文件 / 67 处引用**。组件侧残留很少 —— `AstAbstractComponent` 本就自带
      `theme()` / `lerp()` / `assertContrast()` / `luminance()` / `pickTextColorForBg()`，
      ui 侧只需处理 `AstIcon`(12) / `AstCarousel`(5) / `AstCard`(2)，其余在 demo。
- [x] `ElementTheme` 注解收紧：删除**类级** `@Deprecated`，改标在 13 个便捷 getter 上
      → `lerp`/`luminance`/`assertContrast`/`pickTextColorForBg` 这 4 个**无替代实现**的纯算法
      不再被误报（此前类级注解把它们一起报成过时）。
- [x] 顺带修复该文件的 Javadoc doclint 缺陷：裸 `<`（`contrast < 4.5:1`）被当 HTML 标签导致
      `javadoc` RC=1、两处无目标的畸形 `{@link}`、以及自相矛盾的迁移说明
      （原文「`ElementTheme.primary()` 等静态常量已移除…请迁移为 `ElementTheme.primary()`」，
      核对 `c23f794^` 后确认被删的是**大写**常量，已改正为 `ElementTheme.PRIMARY`）。
- 验证：全量 `javac -Xlint:deprecation` **零 deprecation 警告**；探针确认
      `ElementTheme.primary()` 报**方法级**过时（"ElementTheme中的primary()已过时"）、
      `ElementTheme.lerp(...)` 不再报、`ThemeManager.getCurrent().getPrimary()` 不报；
      `javadoc -Xdoclint:all` RC=0 且零输出；全量 **70 步自检全绿**；`DocSnippetCheck OK（28 篇）`。
- **未迁移（有意）**：`docs/superpowers/**` 是历史过程稿（含早已删除的大写常量 `ElementTheme.PRIMARY`），
  改写等于伪造历史；而 DocSnippetCheck 的校验范围（`docs/components`、`docs/framework`、`README.md`）
  本就**无**任一过时 getter 引用，无需改动。

## 阶段 8 — `AstCollapse` 交互缺陷修复 ✅ 完成（2026-09-11）
用户报告：折叠项默认像是打开的、点击无收起、无法交互。实测定位到**三个独立缺陷**：
- [x] **收起项被父容器拉伸**：`CollapseItem.maximumSize` 恒为 `HEADER_H+contentH`，
      父级 `BoxLayout` 在多出来的高度上按 maximum 分配，`BorderLayout` 又把 CENTER 撑满
      → 收起项内容区实测高 50（视觉上"默认全展开"）。修法：`getMaximumSize()` 的
      **纵向上限恒等于当前 `getPreferredSize().height`**（横向仍允许 `Short.MAX_VALUE` 拉伸）。
- [x] **点击标题文字无响应**：Swing **不做鼠标事件冒泡**（事件只派给**最深**组件），
      点在标题文字上命中的是 `JLabel`，而监听器只装在 `header`/`arrowPanel` 上。
      修法：同一个 `MouseAdapter` 同时装到 `lbl`/`header`/`arrowPanel`，header 加手型光标。
- [x] **首选宽度被撑到 `Short.MAX_VALUE`**：`header`/`contentWrap` 的 preferredSize 宽为 32767，
      顺 `BorderLayout` 一路把 `CollapseItem`/`AstCollapse` 首选宽度撑爆 → JScrollPane 出现
      巨型横向滚动区，右侧箭头被推到屏幕外。修法：宽度改 0（交给父容器），
      并给 `CollapseItem` 实现 `getPreferredSize()`（宽=`max(标题文字+44, 内容宽)`）。
- [x] **附带修复**：高度重排原挂在 `contentWrap.paintComponent`，但收起态内容区高 0 且**不被绘制**
      → 从收起态开始展开时永远触发不了 `revalidate`（面板展不开）。改挂 `CollapseItem` 自身，
      用 `laidOutProgress` 记录上次布局进度，仅在进度变化时重排。
- 回归断言：复现 Demo 的 `JScrollPane > BoxLayout` 嵌套 + 视口高于内容，断言
      收起项内容区高 **==0**、真实高度 **==HEADER_H**、首选宽度 **!= Short.MAX_VALUE**、
      点击标题文字可展开且再次点击可收起、展开后真实高度 **> HEADER_H+20**。
      **4 个反向验证破坏点均产生真实 `AssertionError`（非挂起）**。
- 附带：`AstCollapseDemo` 不再预展开（原 `c1.expand(0)`/`c2.expand(0)` 是"默认打开"假象来源之一）；
      `collapse.md` 补充默认态、点击契约与 220ms 动画说明。
- 验证：`AstCollapse`/`AstCollapseDemo` 自检 rc=0；全量 **68 步（67 自检 + 文档一致性）全绿**；`DocSnippetCheck OK（28 篇）`。
- [x] **同类缺陷全库排查（结论：无其他组件受影响）**：
      - 「首选宽度撑爆」只有 `AstCollapse` 命中；其余 `Integer.MAX_VALUE` 都是**宽度**放开配固定/动态高度
        （`AstAlert` 高=`computeFixedH(360)`、`AstDropdown` 高=1 是分隔条），无纵向拉伸问题。
      - `AstAvatar`/`AstCard`/`AstDropdown`/`AstPagination`/`AstPopover`/`AstTimePicker` 里"未挂监听器的
        JLabel"全是**非交互**文字（计数/占位/后缀/"共 N 条"/装饰字），或所在组件不暴露点击 API；
        页码类可点击件是**自绘组件**自身处理 `mousePressed`，不经 JLabel。
      - **实测区分（真实指针 Robot）**：`mouseEntered/Exited` **不会**因指针移到子组件上而在父容器触发
        → `AstCard` 的 hover 阴影**安全**；只有「按下/点击」才只派给最深组件。故本坑为 `AstCollapse` 独有。

## 阶段 9 — 用户反馈 11 条批量修复（2026-09-11）

一次性修复用户提出的 11 个体验问题，按依赖关系拆成 B1–B8 八个批次。

- [x] **B1 机械修复**（`ff54af1`）
      - `AstIcon`：54 个图标全部补**中文用途注释**（枚举级总览 + 每常量 javadoc），
        顺带给 `setSpinEnabled` 补 `@param` 使 `javadoc -Xdoclint:all` 归零。
      - `AstSelect`：`tagsPanel` 是唯一漏设 `setOpaque(false)` 的容器 → 多选框上方出现
        整条灰色遮盖（加标签后尤其明显）。补 `setOpaque(false)` 即修复。
- [x] **B2 Slider 回跳 / Form 红字 / Steps 压圆**（`ff54af1`）
      - `AstSlider`：拖动/点击时圆点先跳回旧值再动画到新值 —— 新增
        `setValueFrom(int x, boolean instant)`，**用户主动改值走 `anim.go(t,t)` 立即落位**
        （`Animator.go` 会同步回调 `update(from)` 并取消在途动画）；仅程序改值/自动演示播放动画。
      - `AstForm`：校验失败红字不显示（拉大窗口才出现）—— 错误行高在 `paintComponent` 里按
        `"error"` 进度 `setPreferredSize`，但 `setPreferredSize` **不触发布局**，SOUTH 行高恒为 0。
        修法：进度变化时 `revalidate()`（`laidOutErrorProgress` 守卫防每帧抖动）。
      - `AstSteps`：标签压住节点圆 + 简洁风格文字画到容器外 —— paint 把「标签顶端」当基线用
        （漏 `getAscent()`），且首选高与基线是两套互不约束的算式。抽出
        `labelTopY()` / `hLabelBaseline(fm)` / `LABEL_H` 统一几何，首选高改为
        `labelTopY() + LABEL_H + 2`。断言含**绘制级像素**（最上深色文字行 ≥ 节点底）与
        **解析式容得下**（基线 + descent ≤ 首选高）—— 后者专为修掉"像素扫描看不出溢出"
        的空转（画布即首选高，溢出会被裁掉）。
- [x] **B3 Card 间距 / Transfer 按钮 / DatePicker hover 与区间显示**
      - `AstCard`：新增 `setContent(JComponent...)`（多参）+ `setContentGap(int)`（默认 12px）
        —— 多个内容组件由卡片统一纵向排列并加间距，不再紧贴；单参 `setContent` 行为不变。
        内部用 `installContent()` 落地，避免重建时把 `contentParts` 清掉导致 `setContentGap` 失效。
      - `AstTransfer`：中列宽度改为**由按钮文案反推**（`centerColumnWidth()`），
        首选/最小宽 = `2*SIDE_PANEL_W + 2*GAP_H + centerColumnWidth()`；
        并且 `sizeButton` **同时钉住 maximum 与 minimum**（BoxLayout 宽度不足时会把子件
        从 preferred 压向 minimum，只放宽 maximum 挡不住收缩 —— 实测「添加」被压到 34px）。
      - `AstDatePicker`：① 触发框 hover 描边 `BORDER_BASE → PRIMARY`（`boxHover` 通道 180ms，
        静止态无描边）—— 必须覆写 `paint` 画在触发框**之上**，画在 `paintComponent` 会被子组件盖住；
        ② 日历格 hover 浅 PRIMARY 底纹（`dayHover` 通道 120ms），日历面板**自持**
        `AnimationManager`（被弹层 reparent，不在外层组件树内，否则 tick 不重绘日历）；
        ③ 区间显示 `start ~ end` → `start  至  end`（「至」两侧各两空格拉开距离），
        **表单值仍用 ASCII `~`**，`setFormValue` 同时兼容「至」与两侧空白。
- [x] **B4 `AstEmpty` 居中 + `AstTable.setEmptyComponent` + 表格空状态 demo**
      - `AstEmpty` 三个独立缺陷：
        ① `iconType` 路径调用 `AstIcon.paintIcon` 时**未平移画布** —— 该 API 的坐标原点就是
           「图标左上角」（javadoc 明示，它不会自己定位），所以 ICON 被画在 `(0,0)`，
           即父容器**左上角**；修法：`g2.create()` 后 `translate(ix, iy)`。
        ② 图标/文字/按钮**各自算纵向位置**：绘制把图标钉在 `top=12`，`doLayout` 把按钮钉在
           `getHeight()-PAD-h` → 父容器一拉高就成「图标顶、文字中、按钮底」。
           修法：抽出 `blockHeight()` / `blockTop()`，三者作为**一个整体垂直居中**，
           绘制与布局共用同一算式。
        ③ 布局按 `iconSize` 预留、绘制按 `min(64,iconSize)` 实画 → 尺寸不一致（72 预留/64 实画）；
           修法：`effIconSize()` 统一夹紧到 AstIcon 上限 64，`imgW()/imgH()` 与绘制共用。
        另补 `getMaximumSize()`（纵向上限 = 首选高）避免 `BoxLayout` 纵向拉伸；
        新增类型安全重载 `setIconType(AstIcon.Type)`（`null` 回内置插图）。
      - `AstTable` 新增 `setEmptyComponent(JComponent)`：0 行时用空状态组件替换**表体**（表头保留），
        `addRow`/`setRows`/`clearRows`/`setFilter`/`clearFilter` 后自动切换；
        采用「非空时 BodyView 常驻、仅在空+已设组件时换出」的**最小侵入**方案，
        因此表体那套两遍绘制 / 冻结列 / 展开行逻辑完全不受影响；
        `getPreferredSize()` 为空状态留高（至少 3 行）。
      - `AstEmptyDemo` 重排为 2×3 六组：默认插图 / AstIcon 插图 / 带按钮 / 表格空状态 /
        表格（清空数据自动切换，含填充-清空按钮）/ 多行描述+按钮；selfCheck 改为
        真实 JFrame + `validate()` 后离屏绘制，并遍历组件树断言「确实存在表格空状态示例」。
- [x] **B5 `AstSelect` 多选：标签居中 / 溢出 `+N` / 收起时机**
      - ① **灰条**（用户第 10.1 条）：`tagsPanel` 是全组件唯一漏设 `setOpaque(false)` 的容器 →
        用 LAF 灰底铺满整条标签区。已补（B1 已修，本批补**绘制级**回归断言）。
      - ② **标签居中**：原 `center.add(tagsPanel, BorderLayout.NORTH)` 贴顶 → 改 `CENTER` +
        自定义 `TagsLayout`（单行、左对齐、垂直居中）。
      - ③ **溢出省略**：`updateDisplay()` 按可用宽度放入尽可能多的标签，放不下的折叠成末尾
        **“+N” 指示标签**（纯展示、不可关闭）；放标签时**预留** `+N` 的宽度，避免"能放下但
        加了 +N 又放不下"。`getTags()` 文档化：包含 +N（它也是 `AstTag`）。
      - ④ **高度恒定**：`getPreferredSize().height` 恒为 `TIER_HEIGHT[tier]`。
      - ⑤ **收起时机**：多选选中后**不收起**；新增 `installFocusDismiss()`，
        仅失焦到组件与弹层之外 / Esc 才收起。
      - **关键根因（`AnimatedPopup` 陷阱）**：`AnimatedPopup.installContextWatchers()` 装了
        「宿主 `componentResized` → `dismiss`」。旧的 `getPreferredSize()` 在多选有标签时
        `h = max(d.height, tier)`，首次选中让高度 32→40，于是**刚打开的下拉被自己关掉**；
        第二次以后高度已稳定故不再收起 —— 精确复现用户描述的
        「空选择时第一次选择自动收起，第二次及以后不会收起」。
- [x] **B6 `AstMenu` 竖向改为内联手风琴展开折叠**（用户选「内联手风琴式」）
      - 竖向模式下带子菜单的父项：点击**就地展开**子项（内嵌、不再向右弹层），
        再点一次收起；**手风琴**——同一时刻只展开一项（展开新项自动收起旧项）。
        父项右侧加展开箭头（收起指右 / 展开指下，随进度旋转）。
      - 子项：缩进 32px、13px 字号、独立 hover 通道；**选中的子项高亮**（浅主色底 + 主色文字），
        左侧激活竖条也**对准该子项行** —— 直接满足「方便知道当前选择哪个菜单」。
      - 高度跟随动画：新增 `subBlockHeight(i)`/`entryExtentV(i)`/`rowY(i)`/`verticalHeight()`，
        覆写 `getPreferredSize()`（竖向高度动态；用 `isPreferredSizeSet()` 兼容外部显式设置），
        在 `paintComponent` 里比较 `laidOutH` 触发 `revalidate()`。
      - 命中判定改为 `hitTest(px,py) → {父项, 子项}`，`entryIndexAt` / `subIndexAt` 均由它派生；
        方向键改为在**可见行**（父项 + 已展开子项）间移动。
      - 新 API：`setActive(parent, sub)` / `getActiveSubIndex()` / `setExpanded(int)` /
        `toggleExpanded(int)` / `getExpandedIndex()` / `isExpanded(int)`。
        横向模式保持弹层，调用展开 API 无效果。
- [x] B7 `AstNotification`/`AstMessage` 改用屏幕级 `JWindow`（先落地，再抽公共层）
- [x] B8 `AstSteps` next/prev + 切换动画 + demo 边距

- B3 验证：**6 个反向验证破坏点全部产生真实 `AssertionError`** ——
      Transfer 按钮钉住 minimum（`实际宽 34 < 文案所需 68`）、首选宽度写死 520
      （`未把中列所需宽度算进去，实际 520`）、Card 重建清空 `contentParts`
      （`gap=0 时不应再插入间距组件`）、日历格 hover 分支失效（`diff=0`）、
      hover 描边不绘制（`左边缘像素无变化`）、区间分隔符回退 `~`（`应使用「至」分隔`）。
      全量 70 步自检全绿；`DocSnippetCheck OK（28 篇）`。

- B4 验证：**3 个反向验证破坏点全部产生真实 `AssertionError`** ——
      图标不平移（`内容应水平居中：墨迹中心 x=123，容器中心=210（图标未平移会被画在左上角）`）、
      按钮回到钉底（`内容块应整体垂直居中：墨迹中心 y=346，容器中心=260`）、
      空状态切换失效（`数据为空时应用空状态组件替换表体`）。
      `AstEmpty`/`AstTable`/`AstEmptyDemo` 自检 rc=0；全量 70 步自检全绿；`DocSnippetCheck OK（28 篇）`。

- B5 验证：**6 个反向验证破坏点全部产生真实 `AssertionError`** ——
      `tagsPanel` 恢复 opaque（`采样(0xeeeeee)`，正是 LAF 面板灰 = 用户看到的灰条）、
      标签回 `NORTH`（`标签应垂直居中：tagY=0，tagH=21，框高=32`）、
      高度恢复随内容增长（`多选高度不得随选择变化：32 -> 40`）、
      不再生成 `+N`（`溢出时末尾应为 +N 指示标签，实际=很长的选项名称0`）、
      溢出不折叠（同上，实际=`很长的选项名称11`）、
      多选也选中即收起（`多选模式选中后下拉不得收起`）。
      **修正了一处自己写的空转断言**：`getTags()` 把 `+N` 也计入，原 `ts.size()==3`
      实为「2 真标签 + `+1`」凑出，因错误理由通过；已加宽测试容器并补
      `getHiddenTagCount()==0` 前置断言。
      `select.md` 新增「多选的展示与收起规则」小节；`SelectDemo` 增加「📦 溢出折叠」示例。

- B6 验证：**4 个反向验证破坏点全部产生真实 `AssertionError`** ——
      子块高度恒 0（`展开态高度应含 3 个子项, got 120（期望 228）`）、
      竖向回到弹层（`点击父项应内联展开, got -1`）、
      子项点击不触发 action（`点击内联子项应触发其 action`）、
      非手风琴（`手风琴：切换后前一项必须收起, expand_1=1.0`）。
      **修正了 2 处空转断言**：REV-2 原先只测 `toggleExpanded()` API、没走点击路径 → 补
      `dispatchEvent(MOUSE_PRESSED)` 的真实点击断言；REV-4 原先手动 `setProgress` 把
      「旧项是否真的被收起」也抹掉了 → 改为 `sleep(EXPAND_MS+150)` 等动画跑完再断言
      `expand_1 < 0.01f`（教训同 B5：反向验证通过 ≠ 断言合格）。
      `AstMenu`/`AstMenuDemo` 自检 rc=0；`menu.md` 补手风琴小节与新 API 表。

- B7 验证：**5 个反向验证破坏点全部产生真实 `AssertionError`** ——
      通知位置改回 owner 内（`右上角通知 x 应为 2200，实际 84`）、屏幕层不 `show()`
      （`屏幕层窗口应可见`）、通知堆叠间距归零（`净间距应 ≥16px：dy=80，卡片高=80`）、
      Toast 位置改回 owner 内（`Toast 顶部居中 x 应为 1140，实际 84`）、
      Toast 堆叠间距归零（`toasts y-offset by ≥40px; diff=0`）。
      **修正了 1 处自己写的空转断言**：通知堆叠原写 `y1 - loc.y >= 16`，没扣卡片自身高度，
      `OFFSET=0` 时「下移了一个卡片高」照样通过 → 改为 `y1 - loc.y - sz.height >= 16`。
      新增 `org.swelement.core.ScreenLayer`（无边框不可聚焦 `JWindow`、屏幕坐标、owner 关闭自动释放）；
      两个组件均改为「条目持 layer + timer」，收尾显式 dispose（否则 AWT 非 daemon 线程会让自检挂死）。
      `notification.md` 新增「显示在系统屏幕上（不受窗口裁剪）」小节；
      `AstNotificationDemo` 增加「小面板也能看到」按钮（开一个 240×160 小窗口演示）。

- B8 验证：**4 个反向验证破坏点全部产生真实 `AssertionError`** ——
      switch 通道初值不是 1f（`未发生切换时 switch 进度应为 1f, got 0.0`）、
      `next()` 空操作（`next() 后应为 1, got 0`）、
      节点不过渡（`节点必须参与切换过渡：p=0 与 p=1 的节点颜色相同`）、
      连线不过渡（`连接线必须参与切换过渡：p=0 与 p=1 的连线颜色相同`）。
      **主动加了 2 条定点断言**：只用一条「整体 diff > 0」的话，节点与连线两条路径
      任意一条失效都会被另一条掩盖（REV-C/REV-D 都挖到了各自专属断言）。
      新增 `next()/prev()/hasNext()/hasPrev()/getStepCount()`；切换动画为
      「节点底色 + 连接线 双通道 lerp + 进行中节点光环弹出」，时长 `SWITCH_MS=260`。
      `AstStepsDemo` 新增「步骤切换」分组（上一步/下一步按钮 + 状态标签），
      自检改为**真实点击按钮**断言 current 变化（防"号称有交互实际没挂"）；
      各分组补 `EmptyBorder(10,12,12,12)` 边距。

## 备注
- 真实缺口：新组件 `AstEmpty`/`AstNotification`；缺 Demo 的 8 个；缺文档页的 8 个（见 P5.2）。
- `AstBreadcrumb`/`AstTabs`/`AstSteps`/`AstCollapse`/`AstTimeline`/`AstInput`/`AstSelect`/`AstTimePicker`/`AstDatePicker`/`AstMenu`/`AstRadio`/`AstCheckbox` 均**已存在且已有 selfCheck**，本次是增强。
- `AstMessage` 已存在（Toast 式通知），`AstNotification` 在其上封装更丰富的 API（位置/手动关闭/多实例堆叠）。
- 缺陷修复（自检挂死）：`AnimatedPopup.hideWithAnimation` 的 185ms 隐藏定时器只持局部引用、无法取消，且 `hidePopup()` 只停 `openAnim` 不停 `closeAnim`；运行中的 Swing Timer 会让 AWT 事件线程（非 daemon）一直存活 → 自检 JVM 不退出，批量自检偶发 `rc=124` 超时挂死（`AstTooltip` 首次暴露）。修法：新增 `hideTimer` 字段统一管理，`hidePopup()` 里统一 stop 掉 `hideTimer`/`openAnim`/`closeAnim`（顺带修掉「先 `hideWithAnimation` 再 `show` 时，上轮残留定时器把新弹层摘掉」这个既有 bug）；`AstTooltip.selfCheck` 收尾补 `sharedPopup.setVisible(false)` 并断言弹层已摘除。反向验证（去掉收尾调用）得到真实的断言失败 + 挂死（exit=124），还原后 3/3 通过，全量 59 项全绿。
- P4.1 `AstRadio` 按钮样式：新增 `setButtonStyle(boolean)` / `isButtonStyle()` + `fill` 动画通道；按钮态渲染为直角 1px 边框分段按钮（选中=主色填充+白字实心态，未选中=浅底+常规文字，禁用=静音灰）；`getPreferredSize` 按钮态 `height=32 / width=文字宽+40`。`selfCheck` 新增按钮态尺寸 + **绘制级像素断言**（离屏绘制选中态、强制 `fill=1`、采样背景中心须为 `PRIMARY` 不透明；反向验证屏蔽 primary 填充得真实 `AssertionError: button selected bg must be PRIMARY, got ffffff`，还原 exit=0）。新增 `AstRadioDemo`（普通/按钮样式/禁用三组 + `--selfcheck`，Group 互斥组合）；**注意 Demo 在另一包无法访问组件 `protected anim`，其 selfCheck 只做 API/尺寸/Group/绘制不抛错，绘制级像素断言留在组件 selfCheck**。接入 `build.bat`/`run-checks.bat`（59→60 步，含 DocSnippetCheck 校验 26 篇文档）、README Demo 列表、radio.md 补「按钮样式」小节 + 属性/方法表。全量 60 步全绿。
- P4.2 `AstCheckbox` 按钮样式：复用 P4.1 的 Bounded 设计（选中=主色填充+白字实心态、直角 1px 边框分段按钮、禁用=静音灰、按钮态 `height=32 / width=文字宽+40`）；`fill` 通道在 `AstCheckbox` 已存在，直接驱动。按钮态**不画勾选框**（与 Radio 一致，纯文字分段按钮）。`selfCheck` 新增按钮态 API/尺寸 + **绘制级像素断言**（强制 `fill=1`、采样背景中心须为 `PRIMARY` 不透明；反向验证屏蔽 primary 填充得真实 `AssertionError: checkbox button selected bg must be PRIMARY, got ffffff`，还原 exit=0）+ 未选中态 AA（白字彩底按惯例豁免）。新增 `AstCheckboxDemo`（普通/按钮样式/禁用三组 + `--selfcheck`，校验**多选**——X 与 Y 可同时选中）；Demo selfCheck 同样只做 API/尺寸/多选/绘制不抛错（绘制级像素断言留在组件 selfCheck）。接入 `build.bat`/`run-checks.bat`（含 `AstCheckboxDemo`）、README Demo 列表改指 `AstCheckboxDemo`、checkbox.md 补「按钮样式」小节（强调多选、不画勾选框）+ 属性/方法表。全量 60 步全绿、DocSnippetCheck 通过。

## 数据可视化组件 V1（2026-09-17 设计，spec: 2026-09-17-data-visualization-components-design.md）

- [x] 引擎：Scale/LinearScale/CategoryScale（nice ticks）、Series/ChartData、ChartPalette（明暗两套+区分度断言）
- [x] 组件：AstChart 基类（布局/动画通道/hover tooltip/图例）、AstBarChart、AstLineChart、AstPieChart、AstSparkline、AstStatistic
- [x] Demo：AstChartDemo（统一展示 + --selfcheck）；文档 ×5；README/build.bat/run-checks.bat 接入
- 备注：AstTable 单元格嵌入 Sparkline 与 V2 组件（散点/雷达/仪表盘等）见 spec §12 路线图

## 数据可视化组件 V2（2026-09-17 设计，spec: 2026-09-17-data-visualization-v2-design.md）

- [x] 引擎：PolarCoord（极角数学）、XYSeries/XYChartData（点集模型）
- [x] 组件：AstRadarChart（复用 ChartData）、AstScatterChart（XY 双值轴+气泡）、AstGauge（独立轻量）
- [x] 集成：AstTable.setColumnRenderer 注入口 + sparkline 嵌入示例
- [x] 搭车修：饼图负值 clamp-0、Statistic 按内容测宽
- [x] Demo 扩展（雷达/散点/仪表盘/表格趋势列）；文档 ×3 + sparkline.md 增补；README/bat/progress 接入
- 备注：饼图引导线标签、热力图（色标）、漏斗、K线等留 V3（spec §14）

## 数据可视化组件 V3（2026-09-17 设计，spec: 2026-09-17-data-visualization-v3-design.md）✅ 完成（2026-09-18）

- [x] 引擎：ColorScale/LinearColorScale（low→mid→high 三段或 low→high 两段线性插值，预设 blueGreenRed；纯数学件 headless 自检）、HeatmapData（行×列值矩阵，NaN=空格不画不命中不参与极值；构造深拷贝/取值深拷贝/行列名不可变视图，null 行/锯齿行构造期抛 IAE）、CalendarHeatmapData（日期→值，TreeMap 有序，支持范围遍历）
- [x] 组件：AstHeatmap（类目网格热力图——ColorScale 连续着色、右侧垂直渐变色条图例+min/max 标注、可选行列标题、hover 单元格 tooltip「行名 × 列名」、空格不画不命中；paint/locate 共用 computeGrid 几何）、AstCalendarHeatmap（GitHub 贡献图风格——列=ISO 周、行=周一~日，月份/星期标签，未来日期不画）、AstFunnel（漏斗图——ChartData 第一系列驱动、居中对称梯形序列宽度∝归一值、内部标签常显、hover 提亮、负值/NaN 跳过与饼图 clamp-0 同口径）
- [x] 饼图引导线标签：AstPieChart.setLabelEnabled/setLabelLineLength（默认关闭；开启后饼半径收缩至 0.72 腾标签带、角分线外延单斜段引导线、「类目名 百分比」标签左右分侧+同侧 y 步进压缩防重叠、点击标签与图例联动切换显隐；paint/locate 共用 effectiveRadius）
- [x] 清账三件：雷达负值 tooltip 一致化、雷达 8/12 维多维断言、散点 2000 点性能探针（V2 遗留；漏斗 hover motion 接线为 T5 计划缺陷修复，非清账项）
- [x] Demo：AstChartDemo 扩展漏斗/热力/日历/12 维雷达/引导线标签（--selfcheck 全绿）
- [x] 文档：funnel.md/heatmap.md/calendarheatmap.md 新增（示例逐字可编译，DocSnippetCheck 真实编译）+ piechart.md 增补引导线标签节；README 3 行（字母序）、build.bat/run-checks.bat 接入（118→125 步）、本台账
- 备注：K线图未入本期范围（spec §14 留后续）；对比度全状态 WCAG AA 断言内建于各组件 selfCheck

## 数据可视化组件 V4（2026-09-19 设计，spec: 2026-09-19-data-visualization-v4-design.md）✅ 完成（2026-09-19）

- [x] 修复用户记录的四个体验问题：AstChartDemo 信息过载 → 菜单栏导航重构（JMenuBar 分类菜单 + CardLayout 每图一页，PageSpec 页注册表三方共源——菜单/标签/selfCheck 全部从注册表派生）；雷达环档数字与维度 0 标签重叠（环档数字向圆心内侧偏移一个行高）；散点 Y 轴刻度与轴名重叠（轴名移出刻度带左侧，与 axisInsets 预留量一致）；仪表盘刻度文字与色带重叠（刻度标签半径外移半行高，getPreferredSize 130→142）
- [x] K 线图：ColorMode（CHINA 红涨绿跌/INTERNATIONAL 绿涨红跌，仅表达模式不含 Color）、Candle（开/高/低/收不可变值对象，high ≥ max(open,close) 且 low ≤ min(open,close) 校验、doji 按阳线）、CandleData（类目绑定 + Candle 数不超类目数、监听通知）、AstCandlestickChart（影线 1px + 实体最小 2px、烛宽带宽 × 0.6 上限 16px、涨跌色走主题 token、hover 五行 OHLC+涨跌幅 tooltip、错峰相位按类目数归一修复长序列尾部不绘制）
- [x] 瀑布图：AstWaterfallChart（第一可见系列为增量、running 累计浮动柱、负值合法不减项、合计柱 setTotalItem 绝对高度不推进 run、柱间连接虚线合计/缺失断链、增减色共用 ColorMode、NaN 跳过不画不动 run）
- [x] 箱线图：BoxPlotData（五数 min ≤ Q1 ≤ median ≤ Q3 ≤ max 校验、同类目重复抛 IAE、addOutlier 类目未命中抛 IAE、极值含异常点）+ AstBoxPlotChart（须线端帽 4px、箱体 α0.15 填充 + 2px 描边、中位线、异常点空心圆、hover 六行 tooltip）
- [x] dataZoom 缩放滑块：ChartZoom 归一化窗口模型（钳制/最小窗 0.05/监听，纯模型无 UI）+ AstChart 内嵌滑块（绘图区下方缩略条 + 手柄拖动 + 编程式 setRange 即时生效）；折线/散点/K 线消费（paint/locate/类目标签同窗口口径过滤，值域保持全量）
- [x] Demo：AstChartDemo 重构为菜单导航 + 扩 K 线/瀑布/箱线页（共 14 页，--selfcheck 28 checks = 14 页 × 明暗主题全绿）
- [x] 文档：candlestickchart.md/waterfallchart.md/boxplotchart.md 新增（示例逐字可编译，DocSnippetCheck 真实编译）+ README 3 行（字母序）与 Demo 说明改「菜单导航（分类菜单 → 每图一页）」；build.bat/run-checks.bat 接入（125→133 步）、本台账
- 备注：Treemap/Sankey/框选刷选留 V5（spec §2 决策记录）；对比度全状态 WCAG AA 断言内建于各组件 selfCheck

## 数据可视化组件 V5（2026-09-19 设计，spec: 2026-09-19-data-visualization-v5-design.md）✅ 完成（2026-09-20）

- [x] 库级五件（T1/T2）：NaN/±∞ 统一拒绝（消息统一含 "must be finite"）+ 退化域设防（K 线/箱线等值数据 domain 窗宽 ≥ 1）+ zoom 能力门（`supportsZoom`：折线/散点/K 线 true；其余 `setZoomEnabled(true)` 抛 IAE，消息钉住 "zoom not supported by this chart type (supported: line, scatter, candlestick)"）+ AstChartDemo menuGroup 五常量 + run-checks 自检去重（133→130）
- [x] 矩形树图（T3/T4）：TreemapNode（leaf/group 校验、group 值=子值和、不可变）+ Squarify（值降序定型、面积 ∝ 值、常规树纵横比 ≤ 2、手算基准例、path 为原始 children 下标链）+ AstTreemap（铺满绘制区、叶色按 path[0] 顶层子树着色（下钻后按子树内序重着色）、标签宽高均 ≥ 2×caption 行高才显示、hover tooltip「路径名链： 值」、点击下钻 + `drillDown(int...)`/`drillUp()`/`setRoot`、fade 渐入；陈旧布局 EDT 窗口 pathTitle/onPressed 逐层设防——终审修复，反向验证双向真实）
- [x] 桑基图（T5/T6/T7）：SankeyData（节点名非空唯一、链接两端已注册、值有限且 > 0、自环/成环 DFS 拒绝、nodeThroughput = 入 + 出）+ SankeyLayout（列分层最长入边路径深度、列 x 均分、名称序初始 + 3 轮重心松弛交替扫掠、节点高 = thr/max × colAvail、守恒口径：纯源 Σ出段宽 = 节点高/纯汇 Σ入段宽 = 节点高/平衡流中间节点两侧相等/段不溢出节点区间）+ AstSankey（节点矩形按声明序着色、带状贝塞尔连线源色 α0.35、消费侧目标带按源 y 重排无缝平铺、hover 节点优先 tooltip、换数据陈旧布局名字快照守卫）
- [x] 框选刷选（T8/T9）：AstChart 基类 `setBrushEnabled`/`addBrushListener`/`removeBrushListener`（`BrushListener.brushSelected(indices, points)`/`brushCleared`），选区拖拽随动/release 定格、plot 内单击清除、与 dataZoom 并存（press 优先 brush）；散点 = 点索引 + 数据值坐标、折线 = 类目索引 + 带中心像素（基类钩子 javadoc 契约：不得返回 null、坐标语义由子类定义）；Demo 散点/折线页 brush 开关 + 命中数回显
- [x] Demo（T9）：AstChartDemo 扩树图（两层树下钻 + drillUp 按钮）/桑基（能量流三列）页——16 页，--selfcheck 32 checks = 16 页 × 明暗主题
- [x] 文档与全量接入（T10）：treemap.md/sankeychart.md 新增（示例逐字可编译，DocSnippetCheck 真实编译）+ README 2 行（字母序）与 V5 库级变更注记；build.bat/run-checks.bat 接入（130→136 步）；本台账
- **破坏性变更注记（spec §10 承诺）**：数值入参对 NaN/±∞ 从「静默接受/行为未定义」收紧为**入口期 IAE**（消息含 "must be finite"）。受影响入口全清单——
  - `Candle` 构造器：open/high/low/close 四参逐一拒绝；
  - `BoxPlotData.add`（min/Q1/median/Q3/max 五数位）与 `addOutlier`；
  - `ChartZoom.setRange`：startFrac/endFrac（钳制逻辑之前拒绝）；
  - `CalendarHeatmapData.put`：value；
  - `HeatmapData` 构造：仅 **±∞** 拒绝（NaN 保留「空格不画不命中」语义，不拒绝）；
  - `TreemapNode.leaf`（value）与 `group`（子值和）；
  - `Squarify.layout`：w/h 非有限拒绝；
  - `SankeyData.addLink`：value 非有限拒绝；
  - `SankeyLayout.layout`：width/height/nodeWidth/gap 非有限拒绝。
  依赖「NaN 静默通过」的调用方需改为显式过滤；全库既有调用点已核查无波及（T1 报告 §三）。
- 备注：V6 留——对数分位色标、雷达负值、3D、色板覆写 API（spec §10 路线）；对比度全状态 WCAG AA 断言内建于各组件 selfCheck

## 数据可视化组件 V6（2026-09-19 设计，spec: 2026-09-19-data-visualization-v6-design.md）✅ 完成（2026-09-20）

- [x] 色标扩展（T1）：`LogColorScale`（对数感知重映射 `t' = log(1+(base−1)·t)/log(base)`，base ≥ 2、端点精确、单调不减、base→1 线性退化；感知重映射非值域取对数，适用右偏数据、正值域语义）+ `QuantileColorScale`（断点分段线性，`colors.length == breakpoints.length + 1`、断点严格递增、t > 末断点取末色、NaN 走 colors[0]、防御性 clone）；纯数学件 headless 自检（TDD：RED 桩 AssertionError → GREEN）
- [x] Sankey 列内容垂直居中（T2）：`SankeyLayout.assignColumnY` 顶对齐 → 列内容垂直居中（`y 起点 = max(0, (height−contentH)/2)`，内容超高回退顶对齐）；重心松弛每轮重排后保持居中，段 sy/ty 自动跟随；selfCheck 基准逐值平移核对
- [x] `AstChart.setPalette`（T3）：组件级色板覆写——`setPalette(Color...)`/`clearPalette()`/`isPaletteOverridden()`，`palette()` 单点拦截全家族（`ChartPalette.overlay` 静态工厂合成：覆写槽优先、null 槽回落主题默认表、循环取模）；`palette` 字段仅缓存主题默认表，覆写不缓存、主题切换后仍生效；与数据级 `setOverrideColor` 共存时数据级优先
- [x] 清账两件（T4）：`TreemapNode` name 校验对齐 SankeyData 口径（null/trim 空串 → IAE "name cannot be null or blank"，leaf/group 双工厂 + selfCheck 用例）；`AstRadarChart` 负值语义 javadoc 定案（负值按 0 绘制与 tooltip 显示 0，与饼图/漏斗 clamp-0 同族，自 V1 即此行为）+ radarchart.md「负值语义」小节
- [x] Demo/文档/全量接入（T5）：AstChartDemo 热力图页「对数色标」AstSwitch（`setColorScale` 热切换 LogColorScale/blueGreenRed，isSelected() 双向先例，--selfcheck 32 checks 不变）；heatmap.md「色标扩展」节（Log/Quantile 示例逐字可编译，DocSnippetCheck 真实编译）+ README V6 注记 + build.bat/run-checks.bat 接入（136→138 步）+ 本台账
- 备注：V7 留——3D 独立立项 / 主题化色板 UI / 图表导出；对比度全状态 WCAG AA 断言内建于各组件 selfCheck

## 数据可视化组件 V7（2026-09-19 设计，spec: 2026-09-19-data-visualization-v7-design.md）✅ 完成（2026-09-20）

- [x] 图表导出（T1）：`ChartExportUtil.writePNG(JComponent, File, int scale, Color background)`（framework.util 包，与 PaintingHelper 同族——导出本质是 `c.paint(g)` 组件渲染，全组件零改动受益；scale ≥ 1 建议 1-4、null 背景回落主题 fillBlank 不透明、EDT 线程约定、高 scale 内存峰值 javadoc 明示；headless 自检：尺寸 = 组件 × scale、背景角点、内容探针、IAE 组）
- [x] Demo 导出菜单（T2）：AstChartDemo「数据可视化」页「导出当前页 PNG」菜单项——JFileChooser 选目标文件，`ChartExportUtil.writePNG(cards, out, 2, null)` 整页导出（scale=2），EDT ActionListener 线程约定满足；演示层不进 selfCheck（headless 先例）
- [x] 文档级收口（T3）：V6 spec 头部补 ChartPalette final class 实现修订记录 + 状态「已实现」；`QuantileColorScale.colorFor` javadoc 断点域建议 (0, 1]（b₀ ≤ 0 时 t=0 走退化分支返回 colors[1]）；heatmap.md 色标扩展示例补 3 行 import 自包含；theme-system.md 新增「图表色板覆写（三级优先级）」节（数据级 setOverrideColor > 组件级 setPalette > 全局级主题 chartSeriesN）文档化既有通道，无代码变更；README V7 导出注记 + build.bat/run-checks.bat 接入 ChartExportUtil（138→139 步）+ 本台账
- 备注：V8 留——3D 独立立项 / 日历色标联动 / SVG 导出；对比度全状态 WCAG AA 断言内建于各组件 selfCheck

## 布局体系 P1（2026-09-21 设计，spec: 2026-09-21-layout-system-design.md）✅ 完成（2026-09-21）

- [x] 批次（2026-09-21）：布局体系 P1 全量落地（T1-T7）——Space/SizeTier 枚举 + `Theme.getControlHeight(SizeTier)` 档位唯一来源（T1）；六个新组件 AstSpace、AstRow、AstColumn、AstPanel、AstSection、AstGrid（T2-T4，几何断言像素级）；AstForm 升级多列/自适应标签宽/按钮区 AstRow 化（T5）；AstDialog/AstDrawer/AstCard 间距 token 化来源收敛（T6；Card gap 12→16、Dialog footer 按钮间 12→16/垂直 16→24 为微调，已入 spec §9.4 风险表）；「确定性四律」写入 component-design-guidelines.md（T7）；run-checks.bat 147 项全绿。
- 2026-09-22 展示矩阵 rollout：themeCompare 计数器可重入改造 + 47 页全量接入（52 themeCompare + 22 sizeTierRow，55/55 闭合，4 页豁免有据）+ AstBreadcrumb 暗色对比度缺陷修复（8b5d1ae/7028294）；run-checks 121 全绿

## 跨平台自检修复（macOS 全量回归，无 spec——检验驱动）✅ 完成（2026-10-04）

- [x] 批次（2026-10-04）：macOS/JDK 8 复刻 run-checks.bat 全量 158 项自检（run-checks.py 写死 Windows java.exe 不可用，以等价解析器逐条执行），首轮 149/9 失败逐项根因定位后全绿 ×2。修复九件——① Animator 冷启动吞时长（真缺陷：startNanos 在时钟注册前捕获，首动画把 AWT/Swing Timer 懒启动数百 ms 计入时长；锚定收敛到 add() monitor 内 anchorStart()）；② AstTable/AstTableCore 多选合成点击 6 处硬编码 CTRL 改 multiSelectMods()（BasicTableUI 按平台菜单快捷键掩码判 toggle，macOS=Cmd）+ table.md 平台说明；③ AstTableCore span 覆盖格探针起点 38→44 避让高字体锚点墨迹带；④ AstSteps 首选高 max(LABEL_H, 字体 ascent+descent)（macOS 字体高 1px 致标签真实裁剪）；⑤ AstRow 共线断言 ±1 舍入容差（奇数高子项中心 n+0.5）；⑥ AstGantt 像素探针 6 处跳过标签列（灰系类别色 × Quartz AA 灰阶误匹配）+ ESC/F2 系统队列投递自适应回退（macOS 不向无焦点窗口分发合成 KeyEvent，超时直喂 escListenerForTest()，分支逻辑全量受测）；⑦ AstCalendar 采样避让白色数字 AA 边缘 + setProgress("fade",1f) 中和淡入；⑧ 焦点族尽力断言 ×9（TriState/Switch/Radio/Checkbox/Button/Menu/Slider 焦点落地 + FloatField 点击聚焦 + Notification/Message 全局挂载，无焦点/无活动窗口 stderr 注记跳过）；⑨ AstDialog/AstFormDialog 的 ESC/Enter 键路投递自适应回退（GlassPane.escKeyListenerForTest 直喂 / InputMap 动作直执行——macOS 不向无焦点窗口分发合成 KeyEvent，旧失败路径还因对话框未关致 EDT 常驻→套件 120s 超时）。Windows 行为不变（容差/回退在原路径恒等）；失败断言消息补计数与监听器清单（泄漏类问题可直读）。
- 备注：AstFilterBar 自检的 TEXT 回车 postEvent 已同款回退（postActionEvent 直发，不在 run-checks 清单但独立可跑）；AnimatedPopup 自检（992 行）的 ESC postEvent 在 macOS 同样不可达（不在 run-checks 清单、未阻塞），后续若入清单需同款自适应回退；对比度 WCAG AA 断言全平台内建如常。

## demo 演示代码审查修复（2026-10-04）✅ 完成（2026-10-04）

- [x] 批次（2026-10-04）：审查 ComponentShowcase（7859 行结构化审查）/ShowcaseSections/SampleCodeCheck 全量 + i18n 键全量核对（1374 引用键 × 3 properties 零缺失零死键）。修四处：主题切换保持当前页（navigate(currentKey)）；ProgressOverlay 自卸 Timer setRepeats(false)（原永久空转累积）；navigate() 离页全局熄火三循环 Timer（原离页不熄、旧页面组件树被 TimerQueue 强引用滞留）；标题样式区长度按前缀计算（原硬编码 16）。通过项：EDT 纪律/i18n/颜色规范/跨平台雷区全零命中。验证：demo 三项自检全绿（93 面板构建 + 24 样本编译 + 快照工厂）。
- 备注：AstInput 未暴露文档监听是库 API 缺口（searchTimer 150ms 轮询 workaround 已注明），后续可在组件库补文本变化回调。

## demo 排版布局修复（2026-10-04，审查驱动）✅ 完成（2026-10-04）

- [x] 批次（2026-10-04）：探针实测（双语言 93 页量化首选宽 + 最宽子块链根因定位 + 溢出页 948px 渲染取证）发现 6 页横向溢出，根因两类——长提示单行 lbl()（16 处 >70 字，最长 151 字≈1800px）与超宽混合行/双栏。修复七件：WrapLabel 自绘折行组件（HTML 定宽 macOS JDK8 不参与 preferred 弃用）+ 16 处接入；AstTable 860 表独占行；AstUpload 折行段落独占行；AstMessageBox themeCompare 双栏→上下排（643 自绘卡钳不住）+ snapshotView 包私有复用；themeCompare 活单元钳宽 + MAX_UNIT_W 460→410（全场景最窄可用重算）；row() (10,6)→SM/XS token、caption 顶距→SM；fixed() 补 max 钳制。探针回归 6 页→0（zh/en 对称），demo 三项自检全绿，渲染取证确认折行/间距/无裁切。
- 备注：FlowLayout「row换行」检测伪影（首选尺寸按单行算，测不出受限宽换行）已识别作废；messageBoxCompareUnit 内 html 定宽 360 的 msg 标签仍在（卡内 467 单行渲染由 HTML painter 折行兜底，全宽场景无溢出）；中文标点行首禁则未实现（demo 提示文案可接受）。

## AstSelect 多选标签换行多行（2026-10-04，用户需求）✅ 完成（2026-10-04）

- [x] 批次（2026-10-04）：多选标签全量展示不折叠——TagsLayout 换行流式重写（单行垂直居中保持档位高、多行自适应）+ 高度 getter 覆写型显式 revalidate + "+N" 折叠路径退役（文档同步）+ AnimatedPopup.suppressNextInvokerResizeRelocate 良性 resize 豁免（解决「高度恒定防弹层自闭」历史约束）+ filterable 输入框并入标签流。自检改写四断言组（全量/换行/自适应/弹层保持）。验证：四项自检全绿 + 300px/8 标签渲染取证。
- 备注：豁免机制为通用通道，后续 AstCascader 等复用 AnimatedPopup 的组件若做内容增高可同款声明；方向模式（anchorByDirection）下豁免退化为正常关闭（本需求仅坐标模式）。

## 测试体系落地（盘点行动第 1 项，2026-10-04）✅ 完成（2026-10-04）

- [x] 批次（2026-10-04）：JUnit 引入（test/ 根 + lib jar + pom test-scope）+ 首批 15 个数据层单测（Easing/SpcStatistics/Squarify，手算基准）+ tools/run-checks.py 跨平台重写（探测 PATH/JAVA8_HOME；bat/--junit/--discover/--all 四模式）+ 动态发现根治清单漏跑（揪出 DataLoader/GlassPane/PopupPositioner/AnimatedPopup 4 个漏项）+ bat 清单 157→164 + runner 资源自愈（out 资源缺失→i18n fallback→17 项连锁假失败的实测教训）。验证 --all 全绿。
- 备注：junit-compile 曾因 JDK8 javac 不自动建 -d 目录失败（补 mkdir）；AnimatedPopup 在 macOS 由 runner 平台豁免表跳过（窗口缩放事件不派发，待自适应回退后移除豁免）。

## 23 个组件文档补齐（盘点行动第 3 项，2026-10-04）✅ 完成（2026-10-04）

- [x] 批次（2026-10-04）：三路并行（弹层反馈 8 / 表单输入 8 / 数据展示布局 7）补齐 README 文档列全部「—」，API 表对照源码真实提取；form/cascader/tree 旧版重写经 git diff 复核无关键 API 丢失。README 23 处链接替换。DocSnippetCheck 全仓 94 篇 OK。至此组件文档全覆盖（M2-10 完成）。
- 备注：新文档未配截图（docs/screenshots 仅覆盖 50 张旧图，截图补齐可后续用 tools/DocScreenshotGen 批量生成）；DocSnippetCheck 不接受多文件参数（以项目根扫描）——多 agent 并行写作时的自验口径统一为全仓绿。

## AstForm 异步校验（盘点行动第 4 项 / M2-8，2026-10-04）✅ 完成（2026-10-04）

- [x] 批次（2026-10-04）：AsyncRule（同步口径恒通过）+ validateFormAsync（EDT 快取值 → AsyncTasks 后台 Checker → EDT 置错回调；异常包装 i18n 错误）。盘点口径修正：数值范围/日期比较/跨字段三类源码已有，仅异步为真缺口。JUnit 3 例 + selfCheck 四路集成 + demo 查重演示 + form.md 节 + i18n 六键三包与 DEFAULTS 同步（断言闸揪出值不同步笔误）+ runner 资源自愈改无条件拷贝。--all 全绿（164 + 18）。
- 备注：M2 全部完成（6-11 项逐一核对：Table 分页/编辑 V2 ✓、Upload V2 ✓、校验增强本批 ✓、ShowcaseDemo ✓、README/文档 ✓、AstTableModel selfCheck ✓）；后续进入 M3 长期可维护项（Javadoc 80%/常量枚举/无障碍/HiDPI/动画脏矩形/迁移指南）。

## Javadoc 90% + 迁移指南（盘点行动第 5 项 / M3-13、M3-18，2026-10-04）✅ 完成（2026-10-04）

- [x] 批次（2026-10-04）：四 agent 并行补方法级 javadoc ~930 条（纯插入零删除、编译零错误），库口径覆盖率 44%→90%（chart/core 100%、ui 91%、theme 93%）超额达成 80% 目标；composite/util 低项为匿名类 override 惯例不写（抽查确认）。新增 migration-guide.md（概念映射/七项行为变化/工具链/坑），README 链接。修 AnimatedPopup 孤立 javadoc 块；pom 注释更新。--all 全绿。
- 备注：M3 剩余：常量枚举统一（M3-12，Breaking 需 spec 先行）、无障碍基础（M3-14）、HiDPI（M3-15 备案条件任务）、动画脏矩形优化（M3-16）；failOnError=false 保留（跨平台 doclint 历史告警收敛后移除）。

## 常量枚举统一（盘点行动第 6 项 / M3-12，2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：九组件 int 常量域枚举化（不破坏双轨：枚举序数=int 值 + selfCheck 逐值断言守护 + 旧 int 通道 @Deprecated + 枚举重载 null 安全）；int 常量保持字面值（switch-case 编译期常量约束，样板首版 ordinal() 踩坑定案）；库内 168 处调用点迁移枚举通道、deprecation 警告清零；AstIcon 的「枚举+int 别名」为历史先例，AstListPage 等历史 deprecated 不动。验证：像素级奇偶（枚举/int 通道渲染逐位一致）+ 全量重编零错误 + --all 全绿。
- 备注：M3 剩余：无障碍基础（M3-14）、HiDPI（M3-15 条件任务）、动画脏矩形优化（M3-16）；文档示例的 int 用法走 deprecated 通道可编译，随文档轮换渐进迁移；下次 major 版本可移除 deprecated int 通道（Breaking）。

## 交互组件无障碍基础（盘点行动第 7 项 / M3-14，2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：19 个零覆盖交互组件 AccessibleName 全补（构造/状态变化联动 + selfCheck 断言），JDK8 JComponent.getAccessibleContext() null 经惰性覆写（AstWizard B4 先例）；a11y 组 9 键三包+DEFAULTS；纯新增零删除。--all 全绿（164 + 18）。
- 备注：M3 剩余两项均为条件/性能专项——HiDPI（症状出现时实施）与动画脏矩形优化（M3-16，性能专项建议独立批次 spec 先行）；AccessibleAction/Role 精细化与键盘遍历序留后续版本；AstDatePicker 零代码改动（触发框是 AstButton，其 name 联动天然覆盖）。

## 动画脏矩形优化（盘点行动第 8 项 / M3-16，2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：盘点循环动画 repaint 面——AstIcon/AstCircularProgress 组件 bounds≈图标区天然脏区，真热点为 AstLoading 遮罩常驻态每帧全域。spin 回调状态分流（淡变期/FULLSCREEN 全域、常驻 WRAP 脏区 spinnerDirtyRect 与绘制同源几何 + 2px AA 余量）；fade 无独立 listener，淡变期全域即其刷新来源（脏区仅常驻态启用）。selfCheck 脏区四断言。--all 全绿。
- 备注：**M3 全部可执行项完成**（12 枚举/13 Javadoc/14 无障碍/16 脏矩形/17 测试/18 迁移指南；15 HiDPI 为条件任务按设计备案「症状出现时实施」）。盘点行动八项收官。

## run-checks.bat 换行修复 + .gitattributes（用户反馈，2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：Windows 用户反馈脚本不生效——bat 被工具改写为 LF（cmd 解析失败）。恢复 CRLF + .gitattributes 平台换行策略（bat/cmd 恒 CRLF、sh 恒 LF、二进制标记）。近期八 commit 全面复核无其他平台敏感问题。
- 备注：工具链纪律入档——凡改 .bat 文件必须 CRLF 写入（python open 用 newline='\r\n' 或二进制模式）；.gitattributes 已从机制上杜绝（checkout 端强制转换）。

## 基础组件校验（2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：基础件自检 24/24 全绿 + ElementTheme（色彩数学：lerp/contrastRatio/ensureContrast/memo 一致性/null 契约）与 Space/SizeTier（token 定值/档位/单源/单调）JUnit 14 例（18→32）。#409EFF 对白对比度精确基准 2.782:1（手算首版误记 3.03 被 JUnit 纠正——精确基准的校验价值实证）。

## AstAutoComplete 高亮错位修复（用户实测，2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：contains 匹配改后高亮仍取头部（substring(0,prefixLen)）——输入 va 时 JavaFX 高亮 Ja 而非 va。改三段绘制 + indexOfIgnoreCase 同口径命中定位 + 6 条回归断言；全库同类排查无他处。--all 全绿（164 + JUnit 32）。

## 全面审查修复批 1（严重+一般 15 项，2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：四 agent 并行深读全库产出 1S+20G+16M 清单。修 15 项：GlassPane ESC 窗口过滤（发现 getWindowAncestor(JFrame)=null JDK 细节）、AnimatedPopup invoker 覆盖序+外部 Esc、Calendar/Input/InputNumber(Locale+NaN)/Tabs(setRowStatus memo)/Select(ESC 劫持)/Transfer(主题色滞留)/Sparkline(NaN)/ListPage(页码)。--all 全绿。
- 备注：轻微级 16 项清单已归档待批量（LineChart 缓存键/CalendarHeatmap Less/More 硬编码/Carousel resize/TimePicker 倒挂/COMBO null/CrudPage 取消/KpiBoard timer/SPC 错位/ChartZoom reset/Funnel 死代码/Cascader setFormValue/Popover 硬编码/Button setSize/DatePicker x 界/Heatmap 命中偏移/relayout 快照态）。

## 全面审查修复批 2（轻微级 21 项清零，2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：三 agent 并行 A(7)+B(6)+C(8) 修复全部轻微项（契约守卫/死代码/javadoc 对齐/i18n 遗漏/缓存键/几何守卫/性能门控/幻影编辑），多个修复带定向行为验证（Carousel 重锚/负值柱色宽/COMBO null/SPC 标签/KpiBoard 门控）。invalidateRowColorMemo 可见性补修。--all 全绿（164 + JUnit 32）。**全面审查行动至此 1 严重 + 20 一般 + 21 轻微全部修复，零遗留**。

## 第二轮全面审查（2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：四二审 agent 并行验证上轮 42 修复（全部正确）+ 新发现 12 可修项全修：[严重回归] Select ESC 净空对遗留；[一般] popup show(dir) 漏改 / Transfer 递归序+selection 色 / Input 主题色 / Cascader setEnabled / Tree isEnabled / Funnel palette / Loading 监听器泄漏；[轻微] TextArea null / Heatmap 截断 / Pagination 钳制 / Drawer resize 自摘。--all 全绿（164 + 32）。
- 备注（归档为已知限制，后续版本按需处理）：**架构级**——AstAbstractComponent 无 dispose 生命周期（ThemeManager 强引用钉住离屏构造件，需 API 设计决策）；CrudPage 在途装载不可取消（需 worker 句柄架构）；AnimatedPopup 非交互弹层占栈顶致 Esc 排队失效（需 Esc 优先级设计决策）；AstTimePicker/AstPopover 构造即 registerGlobal 从未打开实例滞留（同 dispose 决策）。**UX 级**——AstPopover HOVER 模式 120ms 强制关（不可交互富内容）；AstAlert 关闭回缩动画死代码；AstBadge 三位数字溢出圆。**视觉打磨**——Tree/Segmented/Rate hover 渐出空转（paint 不消费独立记忆行号）；Rate 禁用预览不清；InputNumber long 饱和/holdTimer 无 removeNotify；DatePicker 陈旧 hoverDate；AutoComplete vs Input 过滤口径（trim/空文本）；Tag deprecated int 构造无校验；Select/Transfer toLowerCase 默认 locale。

## 已知限制清偿（2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：15 项已知限制中 12 项修复——Esc 栈顶跳过非交互弹层 / Popover HOVER 交互 / Tree·Segmented·Rate hover 渐出（RED-GREEN 断言）/ Alert 回缩 / Badge 胶囊 / Rate 禁用清预览 / InputNumber 停表+量程钳 / DatePicker hoverDate / AutoComplete 过滤对齐 / Tag 范围 IAE / TimePicker·Popover 懒注册 / Select·Transfer Locale.ROOT。--all 全绿（164 + 32）。
- 备注：保留 2 项——AstAbstractComponent dispose 生命周期（ThemeManager 强引用钉住离屏构造件，需 API 设计决策）、AstCrudPage 在途装载取消（需 worker 句柄架构+removeNotify 钩子）。两轮审查+限制清偿累计修复 66 项（42+12+12）。

## 组件变体清偿（2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：AntD 变体对照缺口核实（对照表初版误报——textStyle/SplitButton 已存在）→ 真缺口 4 项全修：AstSkeleton 骨架屏（四形态+扫光+交叉过渡+isShowing 门控）、AstSearchInput 搜索框（回车/按钮双触发+无按钮模式）、AstInput addon（prepend/append 灰底色块+档位/主题联动）、AstButton link 变体（AA 派生色+下划线+三向互斥）。两个新组件入清单（164→166）+ demo（83→85）+ 文档 + i18n 批 20。--all 全绿。
- 备注：剩余路线图项——树形选择（Tree+弹层组合）、虚拟滚动（性能架构）、拖拽排序（DnD 框架），按需立项。至此 AntD 变体对照覆盖率：按钮 14/14 ✅、输入 14/15（缺树形选择）、Table 16/19（缺虚拟滚动/拖拽/多级表头已有——实际 18/19）、表单 9/9 ✅、反馈 9/9 ✅（Skeleton 补齐）、图表 15/15 ✅。

## AstTreeSelect 树形选择（2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：下拉弹层 + AstTree 组合——路径选中"/"分隔/DFS 筛选剪枝祖先保留/表单契约/86 断言/i18n 批 21/文档。组件 86、清单 167。--all 全绿。输入族变体 15/15 全覆盖 ✅。
- 备注：路线图剩余——虚拟滚动（表格模型窗口化）、拖拽排序（DnD 手势框架），均为架构级需 spec 先行。

## AstTable 行拖拽排序（2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：三层落地（Model.moveRow / Core 手势+视觉+门控 / Facade 回调）+ 合成手势自检 + 四主题 AA 像素断言。开发中发现两个实现缺陷（坐标换算/valueIsAdjusting 泄漏）当场修复。--all 全绿（167 + 32）。**AntD 变体对照表 6 大族全部全覆盖 ✅**。
- 备注：虚拟滚动经分析确认为伪缺口——Swing JTable+JScrollPane 架构天然只绘可见行（渲染优化已内建），大数据量场景实际需求是分页装载（AstCrudPage DataLoader 已覆盖），无需额外实现。

## 实现合理性审查修复（2026-10-05）✅ 完成（2026-10-05）

- [x] 批次（2026-10-05）：六对象审查（Skeleton/TreeSelect/SearchInput/拖拽/枚举双轨/Select 换行）4 合理 0 不合理 → 5 项改进落地：SearchInput 基类、TreeSelect setSelected(Node)+行高 token 化、ScopedKeyCancel 提取、migration-guide 下线策略。--all 全绿（167 + 32）。
- 备注：selfCheck 中 198 处 Thread.sleep 为测试方法基础设施性约束（确定性同步改造涉及全部自检，另行立项）；AnimatedPopup.suppressNextInvokerResizeRelocate 的 600ms 时间窗经审查确认有充分实机证据链支撑（demo 实测调用栈级联派生），不改。

## 演进路线图 W0 准备批 + W1-1 Popconfirm（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次：路线图评审后的第一批（W0 全部 + W1-1）。**W0-1** ci.yml JDK 矩阵分层（8 双平台全量 / 11·17·21 编译+JUnit 冒烟；本地 JDK 26 实证编译零错误 + 三新自检含真窗弹层全绿，决策见 decision-log D1）。**W0-3** AwaitUtil.edtAwait（非 EDT 裸轮询 / EDT SecondaryLoop 嵌套泵双路径；JUnit 5 例 106→111 + selfCheck）+ CONTRIBUTING「维护规则」节（禁新增 sleep 触碰即改 / 巨类触碰即拆）。**W1-1** AstPopconfirm（Element Popconfirm 对齐；AnimatedPopup 直建复刻 Popover 范式，ConfirmCard 紧凑卡片；仅【确定】触发回调、Esc/外部点击零回调——selfCheck 三路径计数断言；确认默认 PRIMARY 可 DANGER、ABOVE、SMALL 钮；REV-A 确认不关弹层 / REV-B 外部点击误触发 均真实 AssertionError）。四覆盖齐（120 篇文档 / README / Showcase registry 120→121 + MIN_REGISTRY 96→97 / run-checks 193→195 + build.bat + run-tests 16 套件）。i18n 批 66（13 键四源，Python CRLF 保真锚点插入）。
- 沉淀：合成鼠标事件必须 9 参构造器显式 BUTTON1（8 参 NOBUTTON 经 LightweightDispatcher 抛 IAE——D8 留档）；out-test 陈旧 test/java 类树清理（误编译遗留致 --junit 9 例 IllegalAccessError，D 决策日志外记 CHANGELOG）。
- 待用户决策：U1 Central 命名空间（io.github.* / 买域名保 org.swelement / GitHub Packages）；U2 1.6.0 发版切分（本批后即发 or 含 Backtop）。见 docs/decision-log.md。

## 演进路线图 W1 批次二：DatePicker 快捷选项 + AstBacktop（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次：**W1-2** 区间快捷列（setShortcuts + DateShortcut 六预设工厂 + of 自定义；点击时刻求值；点击=选值+fire+关闭；REV-1 反向验证）；**W1-3** AstBacktop（extends AstFloatButton + bind 滚动状态机 + 一次性 Animator 平滑回顶；REV-2 反向验证；停点断言）；**U1 落地** pom groupId → io.github.Liuxiaocy（包名/模块名不变）。四覆盖：backtop.md（121 篇）/README/Showcase（registry 121→122、MIN_REGISTRY 97→98、datepicker 页快捷节）/build+run-checks（196 项）。i18n 批 67（13 键四源，排序位插入）。
- 备注：AstBacktop 定位哲学沿 FloatButton（宿主 JLayeredPane 承担角位）；监听生命周期沿 AstAnchor 显式 unbind（A1 dispose 批统一收口）。DatePicker 单值模式快捷为 V1 边界（静默忽略）。demoAvatarGroup 首行曾被误拼（Edit 换行事故）当场修复。

## 演进路线图 W2 批次一：A1 组件生命周期契约（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W2-0/1/2，spec 2026-10-26-dispose-lifecycle）：**弱引用注册表** core.WeakListenerList + ThemeManager/AstMessages 换装（离屏构造件 GC 自动出表——台账「ThemeManager 强引用钉住离屏构造件」欠账清偿；活组件语义不变；顺带收敛注册竞态）；**dispose 契约**基类 dispose()/onDispose()/isDisposed()（终态防复活、不抛 use-after-dispose）；**CrudPage 在途取消**（句柄 + cancel(false) + isDisposed 守卫 + onDispose 收口；removeNotify 不取消——实施期修订，见 D12）。
- 验证：四自检（ThemeManager/AstMessages/基类/CrudPage）JDK 8 与 26 双跑全绿（含弱引用 GC 泄漏探针）；REV-A1 反向验证（中和双守卫 → rows=3 落表被断言拦截，附挂死旁证：断言先于 host.dispose 抛出致 AWT 滞留——B7 既知模式）。台账「已知限制」清偿第二项完成。
- 备注：N2 实时刷新（W2-5）现在有 dispose 钩与句柄范式可依。

## 演进路线图 W2 批次二：Select 远程搜索 + allowCreate（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W2-3，spec 2026-10-26-select-remote）：远程供给器（去抖 token/打开即取/整组替换不二次过滤/loading 文案/选中保留/三守卫）+ allowCreate（严格匹配判定、CreateOption 物化走既有 choose 路径）+ setOptions 全量替换。i18n 批 68（4 键四源）。demo 远程节 + select.md 增节。
- **D13 立案（AnimatedPopup）**：弹层开着关窗 → dispose 级联中同步摘除打断 AWT 迭代（IOOBE 实证）。推迟一拍修复试验挂其自检（同步关闭时序依赖）→ 回退立案待专项批。教训：REV 断言取证被 finally 内 D13 崩溃掩盖（异常替换）——finally 兜底动作也可能吞取证，REV 场景须保证收尾路径与断言解耦。
- 验证：AstSelect 全量自检 JDK8/26 绿；弹层族 8 组件自检回归绿；DocSnippetCheck 121 篇；全链 --all（见 CHANGELOG 批注）。

## 演进路线图 W2 批次三：AstTree 懒装载（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W2-4）：TreeNode 懒标记（hasChildren 含未载语义）+ ChildLoader 契约（EDT 回调、null/空落叶）+ expandNode 懒路径（增量物化、防重入、终局守卫、onDispose 清在途）。selfCheck 六场景 + REV-F2 干净咬合；tree.md 增节 + demo 实景 + i18n 批 69。
- 备注：REV 取证采用「回调引用直持 + dispose 后手动投放」——确定性命中，规避 F1 批 D13 时序噪声教训。

## D13 修复专项：AnimatedPopup 关窗级联崩溃（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次：insideAwtTeardown 栈判别器（removeNotify 帧特征）+ hidePopupOnTeardown 静默收尾；AstSelect 回归场景去 ESC 规避改真实路径；REV-D13 中和后 IOOBE 精确复现；弹层族 9 件回归绿；AnimatedPopup 自检逐字不变（判别器方案与"整体推迟"方案的分水岭）。
- 备注：D13 由 W2-3 批立案，本批清偿。修复哲学：**精准识别不安全窗口期**（栈特征）而非改变全局时序——行为面收窄到崩溃那一帧。

## 演进路线图 W2 批次四：N2 实时数据契约 + 1.7.0 发版（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W2-5，spec 2026-10-26-n2-realtime）：CrudPage 定时刷新（可见性门控 + 终局停表）+ AstTable 行闪示（getRowFlashMs token + primaryFillTint 渐隐 + memo 旁路 + 一次性驱动）。REV-N2 咬合（size=0）。demo 实时刷新实景 + 双文档增节 + i18n 批 70。**W2 全批收官，发 1.7.0「数据链路」**。
- 教训：混合行尾文件里 python 替换必须 CR 兼容双试；REV 门未编译先移除的时序乌龙；子 shell 引用 $J8 变量失症的并行写法在 Git Bash 下不可靠——sequential 最稳。

## 演进路线图 W3 批次一：BrandTheme 品牌主题定制（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W3-1/U1）：overlay 构建器（build 即注册热替换）+ light/dark 双基座子类（light 三字面量位改公式；dark static final 缓存位显式重算——基座字段覆写会短路接口默认虚调用，实现期发现并同步 javadoc）+ properties 导入导出 + Showcase 主题编辑器页（123 页）。REV-W3 咬合。门禁 196→197。i18n 批 71。
- 教训：全新 JVM 首个 registerTheme 会成为 current（registerTheme 契约）——广播类自检先归位基线；demo 里 Timer 自引用初始化（先构造后挂监听）。

## 演进路线图 W3 批次二：全局密度档 Density（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W3-2/U2）：Density 三档梯表 + ThemeManager.setDensity（复用主题广播，同档 no-op）+ getControlHeight 唯一来源挂接（DEFAULT 零漂移）。REV-W32 咬合。demo 主题编辑器页密度分段钮。i18n 批 72。门禁 197→198。
- 备注：布局体系 P1 的档位收敛（T11 迁移）在此兑现——AstInput/InputNumber/Select 等主力件早已全数走 getControlHeight，密度档改一层全局生效；AstFloatField {48,44,40} 为浮动标签空间语义有意例外。

## 演进路线图 W3 批次三：DatePicker 弹层键盘（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W3-3 之 DatePicker 件）：方向键移日/PgUp·PgDn 翻月/Enter 选定/Esc 沿用全局栈；键位随弹层装卸 + 游标 focusRing 环（I1 视觉语言）。REV-W33 咬合。demo hint 值更新 + 文档改口。范围申报：range 键位与手输解析仍延后；Cascader 弹层键盘（W3-3 另一半）转下批。

## 演进路线图 W3 批次四：Cascader 弹层键盘 + 1.8.0 发版（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W3-3b）：↑↓→←/Enter 多级导航（走既有 onColumnClick 路径）；键位随弹层装卸 + focusRing 内缩环（首测踩中行缘像素探针 → 内缩 4px）。REV-W33B 咬合。cascader.md 增节。**W3 全批收官，发 1.8.0「主题定制」**（W3-4 HiDPI 为条件任务待用户侧环境）。

## 演进路线图 W4 批次一：AstCommandPalette 命令面板（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W4-1/N1）：Ctrl+K 居中面板（TOP_CENTER）+ 实时过滤（title 排前）+ ↑↓/Enter/点击行（先收起再执行）+ 幂等注册/热键可换（零尺寸组件承载 WHEN_IN_FOCUSED_WINDOW）。REV-W4 咬合。Showcase 挂全局面板（三命令实机 Ctrl+K 可用）。i18n 批 73。门禁 198→199。
- 备注：Enter 计数断言初版空转（点击步未清计数器）——当场补 reset；a11y selectedBg 派生复用 ElementTheme.ensureContrast（AstCascader memo 版不可跨类）。

## 演进路线图 W4 批次二：LLM×DynamicForm 契约层（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W4-2/N3）：MiniJson（手写 JSON，行:列 定位）+ DynamicFormSchema（validate 错误列表回喂范式 / RADIO 归一 / 未知键严格）+ SCHEMA_DOC + llm-form-schema.md + Demo 贴 JSON 即时渲染页（125 页）。JUnit 111→117（18 套件）；门禁 199→201；i18n 批 74。
- 教训：python 直写 Java 源码时转义双层的坑（\n/\u 在 python 字面量先爆）——一律 chr() 组装或文件模板 + Edit 修；javadoc 内裸 \b\f\uXXXX 对 javac 非法（措辞规避）。

## 演进路线图 W4 批次三：AstColorPicker（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W4-3/F5）：SV 两段渐变 + hue 彩虹条 + hex 输入 + 预设色板；表单契约 #RRGGBB。REV-W43 咬合（NPE 型响应）。colorpicker.md（124）+ demo 页（126）。i18n 批 75。门禁 201→202。
- 备注：hex/parseHex 从包内升 public（DocSnippetCheck 编译文档示例时拦截——公共工具方法本就该开放）；测试序列首版踩了 HSB 状态依赖（SV 拖到黑后 hue 无效——先 SV 到纯色再 hue 才有意义）。

## 演进路线图 W4 批次四：图表增强三件（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次（W4-4/F7）：K 线微缩阴阳烛缩略图 + 瀑布/箱线 dataZoom 放开（窗口化绘制，run 累计全量语义保持）。三图自检回归绿 + 全链 ALL PASSED。
- 备注：@Override 注解插入位置错序（双 @ 编译错）、CandleData API 是 get() 非 getCandle()、Candle 字段私有走 getter、waterfall zFrom 声明在 gridline 前后重复——四个编译错逐修，全链全绿后入账。

## 1.9.0 发版（2026-10-26）✅

- W4 全批收官：CommandPalette + LLM×DynamicForm + ColorPicker + 图表增强。门禁 202 项全绿。

## Backlog Q5：文档站（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次：docsify 可搜索静态站（124 篇 md——111 组件 + 10 指南 + 3 工程文档）+ 七分类侧栏自动生成 + 全文检索 + 代码高亮/复制 + 图片缩放。启动：`python -m http.server 8080 -d docs` → `http://localhost:8080`。README 加入口行。bat 登记收尾提交（W3/W4 六自检类）。全链 ALL PASSED。

## Backlog A3：属性绑定层 AstBindings（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次：fireValueChange 自持 PCS 通道 + bind/bindBidirectional/aggregate 三档 + binding.md（125）。门禁 202→203。全链 ALL PASSED。
- 教训：Component.firePropertyChange(String,Object,Object) 是 protected——外部不可调；解法 = AstBindings 自持 PropertyChangeSupport per component（Map<field, PCS>），不碰组件类层次。

## Backlog N5+Q3：Figma token 导出 + japicmp API 守护（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次：N5 ThemeTokenExporter（32 token 四族 → Figma Tokens JSON）+ Q3 japicmp profile（api-diff HTML 报告，2.0 deprecated 移除护航）。门禁 203→204。全链 ALL PASSED。

## Backlog F6 收官：AstImage + AstEllipsis（2026-10-26）✅ 完成（2026-10-26）

- [x] 批次：AstImage（缩略图+全屏预览缩放旋转平移）+ AstEllipsis（超宽自动截断+tooltip 全文）。Element 全家桶组件对照 100% 覆盖。image.md + ellipsis.md（127 篇）。门禁 204→206。全链 ALL PASSED。

## 1.9.1 发版（2026-10-27）✅

- Backlog 五批收官（文档站/绑定层/Figma 导出/japicmp/Image+Ellipsis）。Element 全家桶 100%。门禁 206 项。

## W3-4 HiDPI 实测闭环（2026-10-27 用户实测）✅

- [x] 用户在 125%/150% 缩放环境下实测：全量门禁通过、动画脏矩形与 1px 线条无异常。W3-4 收官——路线图最后一件用户侧配合项完成。两项条件防护（组件设计规范）确认不需实施。README 已知限制改口。

## Maven Central 首发（2026-10-28）✅

- io.github.Liuxiaocy:swing-element-ui:1.9.1 已发布到 Maven Central——公网坐标可拉。
- 首发过程：GPG loopback 配置（Windows GnuPG 2.4.9 pinentry 弹窗阻塞→gpg.conf pinentry-mode loopback + agent.conf allow-loopback-pinentry + agent 重启）→ maven-gpg-plugin 3.2.4 在 Windows 与 GnuPG 2.4.9 不兼容（Exit code 2 持续）→ 手动签名+打包（gpg --detach-sign + md5/sha1/sha256/sha512 + Python zipfile 正确路径）→ Portal Upload Bundle 一次通过。

## Backlog Q2：selfCheck 确定性化试点（2026-10-28）✅

- [x] 试点批：AstDialog 5 处安全替换（show→edtAwait glassPane 可见 ×3、click→edtAwait result 回调 ×2），26 处保留（15ms 事件间微间隔 + 按键投递等待 + dialog 关闭等待——各有必要语义）。全链 ALL PASSED。
- **Q2 范式定案**（后续文件逐批推进）：① 识别等待目标（显示/隐藏/回调/动画完成）；② 仅替换「等状态变化」类（条件可判定）；③ 保留「事件间微间隔」（15ms）与「EDT 外按键投递等待」（120-150ms 事件队列序保证）；④ 每文件需逐 sleep 读懂上下文——不可批量正则（Pattern C 死锁教训：dialog 关闭等待被误配为"显示"条件 → edtAwait 3 秒超时 × 多处 → 累积挂起）。
- 存量 302→297（AstDialog -5），余 20 文件按优先级排序：AstFormDialog(21) / AstCascader(14) / AnimatedPopup(14) / AstMenu(13) / AstFormDrawer(11) 依次推进。

## Backlog N4+Q3b：无头报表 + JaCoCo（2026-10-29）✅

- [x] 批次：ReportExporter（深布局+滚动展开+PNG 导出）+ JaCoCo coverage profile。门禁 206→207。全链 ALL PASSED。

## Backlog F7-c：crosshair 下沉基类（2026-10-29）✅

- [x] AstChart 基类：crosshairEnabled flag + setCrosshairEnabled/isCrosshairEnabled + paintPlot 后绘制纵向虚线（CategoryScale.bandCenter 定位）。AstBarChart 默认开。门禁 207 项全绿。

## Backlog Q2 主力批：sleep→edtAwait 64 处 / 8 文件（2026-10-29）✅

- [x] 存量 297→233（-64）。替换：AstFormDialog 20（被并行会话提交 3594a13 卷入入库，见下）/ AstCascader 12（f719184）/ AstMenu 9（1a46c87）/ AstFormDrawer 10（174c13b）/ AstNotification 6（9243edd）/ AstMessageBox 5（7c4f4fe）/ AstSelect 2（34b08f5）。AnimatedPopup 14 处全保留（见判据③）。
- **保留判据定案**（在试点三类之外新增）：① 事件间微间隔（clickComponent/clickRow 内部 15-20ms + 点击后 50ms 观测缓冲）；② EDT 外按键投递等待（ESC 队列投递 + 平台降级直喂分支——条件等待超时会杀死降级路径，AstFormDrawer 本轮实测降级分支被真实走到）；③ 动画时钟结算组合（sleep+tickAll：条件生产者是 sleep 后的手动 tick，纯条件等待必挂；且 450ms>动画时长+手动结算兜底，本身确定性不 flake）；④ 负向验证（等「没发生」——停驻期内移开不弹 / resize 后弹层不关 / 全链重排泵完不误关，条件等待表达不了）；⑤ 队列接续瞬态（MessageBox 自带队列连续接续，「关闭态」是瞬态，轮询可能错过采样窗口——Pattern C 变体防护）；⑥ fetch 内模拟服务端延迟（业务仿真非测试等待）。
- **条件设计两教训**：挂载等待须含布局完成度（AstFormDrawer findDrawerCard!=null 在动画中间态 240x0 假通过→断言红，补宽高>0 后通过）；排队相位条件须含队首标识（AstNotification visible==2 在 n1 未摘除的早期态也成立，条件加「n2 为队首」防误判）。
- **条件与实现同源**：AstSelect 清除 × 用 anim "clear" 通道 progress>0.99（912 行 <0.5 不可点契约同源）；AstMenu 用 hover_N/expand_N 通道与 isSnapshotAnimating()/getParent() 公开 API。
- 全链 --all：bat 208 项中本批 7 文件全 PASS；5 个既有 flake（AstTable/AstLineChart/AstTableCore/AstMasterDetailView/AstBomExplorerView）连续运行时失败、单独重跑 5/5 通过，与本批改动无依赖（其存量 sleep 是后续批次目标）。
- **事故记录**：并行会话（N4/Q3-b）在 00:18 提交 3594a13 时 git add 卷入本会话已改好的 AstFormDialog.java（20 处替换随该提交入库且已推送，不拆历史）。后续多会话并行时：只 add 自己的文件、提交前核对暂存区、改完立即提交缩小窗口。

## Backlog Q4：性能基线入 CI（2026-10-29）✅

- [x] perf-baseline.yml：定时跑 UiLargeBench + BenchRunner，2× 阈值告警（非硬失败），Artifact 保留 30 天。

## Backlog Q2 第二批 + 全链 5 失败根因修复（2026-10-29 深夜）✅

- [x] **run-checks.py JDK 探测缺陷修复（c16d529）**：三轮全链固定 5 失败件（AstTable/AstLineChart/AstTableCore/AstMasterDetailView/AstBomExplorerView）静止环境 100% 复现——systematic-debugging 四阶段排除（sleep 面 0-2 处 / 120s 超时排除（单跑 2-5s）/ 按序复现 57 项全过（硬编码 JDK8））定位：find_java 缺 bat 同款 `jdk1.8.0_311` 硬编码回退 → PATH javapath 指向 JDK 26 → 5 个版本敏感自检断言红。修复后 --all ALL CHECKS PASSED。此前「全链 ALL PASSED」均出自 bat（硬编码 JDK8），py 首次接管全链即暴露。**教训：py/bat 双实现声称等价时，环境探测逻辑必须逐分支对照。**
- [x] Q2 第二批 35 处替换（233→198）：AstDialog 15（7d6fa5c，试点 26 保留重审——键位相/遮罩/拖动段）/ AstMessage 5（c3585b0，与 Notification 同构）/ AstRichTooltip 3（476e9cf）/ AstDrawer 6（9727489）/ AstDatePicker 6（b5b0733）。Animator 8 处全保留（sleep+tickAll 时间基准构造——sleep 时长本身承载动画进度语义，如「已跨 2 个周期边界」，非等待类）。终验全链 ALL CHECKS PASSED。
- **条件设计新教训两条（实测踩到）**：① 等断言的真目标而非中间信号——AstDialog T7 首判「回调到达」但焦点陷阱 policy 还原在关闭动画之后（回调早/还原晚），首版在动画期返回致断言红，改为直接等 `policy==savedPolicy`（还原蕴含回调）；AstDrawer 关闭同理等 `closed && policy 还原`。② 几何断言须等动画进度终值——AstDrawer 拖宽用例首判「卡片挂载且宽高>0」在滑入推进期即成立（bounds 挂载即就位、位置随动画平移），拖拽断言拿到中间态 x=784，改为等 `DrawerPanel.progress>=1`。
- 两处条件变量重置（AstDialog T2/T7 前 res[0]=0——残留值与目标值相同时「!=0」类条件假通过；交接注意事项的实证）。

## Backlog A4 试点：AstTableCore 类型转换提取（2026-10-29）✅

- [x] 试点批：convertEditorValue（73 行静态纯函数）→ TableCellConverter 独立类；AstTableCore 保留委托（调用方零改动）。A4 范式确立：识别→提取→委托。全链 ALL PASSED。
- A4 后续（触碰即拆渐进）：CoreHeader 内部类(181 行)→顶级（需解外类引用）；CoreTable(769 行)→顶级；颜色派生(118 行)→TableColors；撤销/重做(38 处引用)→TableUndoManager。

## Backlog F8：AstMentions 提及输入（2026-10-29）✅

- [x] 批次：@ 触发 + 实时过滤 + 键盘/鼠标选择 + 替换插入 + 提及回调。mentions.md（129）。i18n 批 77。门禁 207→208。全链 ALL PASSED。
- 教训：replaceRange 期间 DocumentListener 回调读 caret 可能越文本长度（中间态）→ detectTrigger 边界钳制；setText 后需手动 onTextChanged（listener 在 caret 移动前已触发）。

## Backlog Q2 收官批：剩余 55 文件全量判定（2026-10-29）✅

- [x] 并行会话停止后环境干净，对剩余 198 处 / 55 未审文件全量侦察判定：**12 处替换 / 9 文件**（批次 14-22：AstAlert 2 / AstProgressOverlay 2 / AstTooltip 1 / AstInput 1 / AstSearchInput 1 / AstLoading 1 / AstShellPage 2 / AstDescriptions 1 / AstForm 1），**其余全部判定保留**。存量 198→186；302→186（-116 替换，试点 5 + 主力 64 + 二批 35 + 收官 12）。终验全链 --all ALL CHECKS PASSED。
- **保留判据补全**（七类，收官批新增三类）：⑦ 已是条件轮询结构（focus 轮询 ×8 文件、GC 轮询 ×3、Debouncer/Throttler/UiLargeBench/PrintUtil/AsyncTasks/awaitTrue 等自制等待——无 flake 面不动）；⑧ **core 包分层约束**（KeyboardInputSource/ThemeTransition/GlassPane 3 处可判定但 core 零 framework import 先例——不为替换破坏包依赖方向）；⑨ **onComplete 时序**（AstInput 实测：可交互性在动画 onComplete 的 syncClear 里设置，仅查 progress>0.99 在倒数帧放行致点击失效——须 !isRunning && progress 双条件）。
- **收官实测回退 1 处**：AstDescriptions 第二处停驻等待实为负向「不弹」验证窗口（断言即"不应弹出"），误换正向挂载条件 3s 超时挂——判据④负向验证的又一实证。
- 业务仿真类 sleep（模拟服务端延迟/fetch 往返，ComponentShowcase 5 处等）与 helper 定义（ms()/sleepMs() 包装，实际调用处无数）均非等待点，保留。
- **Q2 总结**：302→186（消 116 处「等状态变化」类），edtAwait 全仓 126 处；剩余 186 处全部有明确保留理由（微间隔/按键投递/动画时钟结算/时间基准构造/负向验证/队列瞬态/平台降级依赖/GC 与焦点轮询/业务仿真/core 分层/onComplete 时序/helper 定义）。「逐 sleep 读懂上下文」范式全程有效：收官批 12 处替换中 2 处经实测修正（AstInput 时序、AstDescriptions 回退），无一盲换。

## 1.9.2 发版（2026-10-29）✅

- Backlog 六批收官（crosshair/CI 基准/拆分试点/报表/覆盖率/Mentions）。门禁 208 项。路线图 37/39（95%）。

## Backlog U5 前半：日语语言包模板（2026-10-29）✅

- [x] 65 核心键日语翻译（docs/framework/messages_ja.properties 模板——移入 resources 需同步扩展 AstMessages.selfCheck 完备性断言）。i18n 键体系对第三语言支持已验证。路线图 38/39（97%）。

## Agent-Ready Phase 1（P0）：清障 + 机器可读索引（2026-10-29）✅

- [x] 批次（8 提交）：setup-idea.bat 转义修复——\b/\r 两字符被删致 JDK 探测与资源拷贝失效（79a75ad）/ 停更快照引用同步 + sidebar 死链清理 ×4（e7da9f2、be5500d）/ 自检计数口径收敛——三处死数字改指 run-checks.bat 权威清单（fd0bd97）/ CatalogGen 生成器——components.json + 主题 token JSON ×2 + 四覆盖校验 v1（aaa0bd4）/ bat 清单校验改行内 token 精确匹配（456f3dc）/ run-checks 挂载 CatalogGen --verify/--selfcheck 门禁两项 208→210（8f08dad）/ AGENTS.md 机器可读入口节——Agent 查组件先读 components.json（a8c9cea）。
- 背景结案：CodeWiki.md / docs/components.md 删除与构建产物出库由祖先提交 e3aa9db / f18cb06 完成，本阶段核实后按「已被取代」结案；4 个零文档页组件（AstAutoComplete / AstCircularProgress / AstSearchInput / AstSegmented）以 docGap:true 标记（KNOWN_DOC_GAPS），待补页后恢复严格门禁。
- 门禁证据（all-gates.bat 三段全绿，exit 0，总耗时 595s）：[1/3] build——BUILD OK + 组件自检链全过 + DocSnippetCheck OK（129 篇文档）+ CatalogGen verify OK（3 files）+ SampleCodeCheck OK（24 示例片段）；[2/3] run-checks——ALL 210 CHECKS PASSED；[3/3] run-tests——JUnit OK (117 tests) + ALL DATA-LAYER TESTS PASSED。

## Agent-Ready Phase 2（P1）：单项回路 + Agent 工具门面 + 示例注册表 + 遗留清偿（2026-10-30）✅

- [x] 批次（13 提交）：实施计划（ea771ef）/ run-checks.py --single 秒级单项回路 + --json 结构化输出，修多命中退出码取首个非零（9aa9798、1f0887c）/ agent 工具门面四件——UiVerifyTool 单组件自检子进程化·结构化结果可回喂（2042205）、UiRenderTool L1 反射渲染+组件树快照+输出白名单（b980334）、CatalogTool 目录查询 + ThemeTool 主题/对比度预检（68c076f），修子进程 JDK8 回退链与 JDK8 兼容编码参数（14f4abe）/ ShowcaseRegistry 抽取（示例工厂可复用）+ UiRenderTool L3 --example（7eea004）/ docGap 四页补齐 + KNOWN_DOC_GAPS 清空·CatalogGen 四覆盖恢复严格（53345a2、ad34a8f）/ 遗留五件——javac 计数、all-gates 注释、bin-build ignore、run-visual GBK 误切修复、api-checklist 对账（fadc92e）/ run-checks 挂载 agent 四类自检 210→214（f256958）/ CHANGELOG + 本台账登记（本提交，Phase 1 同款不列自身哈希）。
- 背景结案：Phase 1 遗留的 KNOWN_DOC_GAPS 四组件（AstAutoComplete / AstCircularProgress / AstSearchInput / AstSegmented）补页后清空、四覆盖校验恢复严格；Phase 1 终审遗留五件全部清偿；H1 注册表三缺口（AstEllipsis / AstImage / AstMentions 的 Showcase Entry，F 批入册晚于 EXPECTED_COMPONENTS 冻结的纯遗漏）转 Phase 3 待办。
- 门禁证据（all-gates.bat 三段全绿，exit 0）：[1/3] build——BUILD OK + 组件自检链全过 + DocSnippetCheck OK（133 篇文档）+ CatalogGen verify OK（3 files）+ SampleCodeCheck OK（24 示例片段、31 签名、24 段样本编译）；[2/3] run-checks——ALL 214 CHECKS PASSED；[3/3] run-tests——JUnit OK (117 tests) + ALL DATA-LAYER TESTS PASSED。

## Agent-Ready Phase 3（P2）：MCP server + Showcase 拆分 + 质量收敛（2026-10-30）✅

- [x] 批次（14 提交）：实施计划（abc16e7）/ assertContrast 收敛 ElementTheme 单实现——SelfCheckBase/AstAbstractComponent 委托，纯等价重构（dd9d479）/ Showcase 每面板非空像素断言——渲染冒烟门禁 R10，深布局+众数背景参照 diff>100（444c608）/ CHANGELOG 补 210/214 计数口径（2f16abf）/ 工具健壮性三件——UiVerifyTool 读流线程化+超时可达（292738a）、UiRenderTool 构造选择稳定化/快照降级/CatalogRef 收敛+EDT 防护（95f1f56）、run-checks.py 输出收敛与 idx 连续化（07a4072）/ Showcase 按分类拆分至 showcase 包——9826→1617 行，九分类页+ShowcaseKit，reg 序列 126 条与行级双比对证等价（1623e2b）/ H1 三缺口补 Entry——Ellipsis/Image/Mentions，registry 126→129、EXPECTED_COMPONENTS 98→101、i18n 六键三包含 DEFAULTS 同步（7040840）/ stdio MCP server——7 工具薄壳映射四件套、权限分级（tier+参数白名单双防线）、JSONL 日志+7 天轮转、build-mcp.bat+README（0c46ab2）/ pom 发布物排除 demo/agent——compiler+source 两插件 excludes（4c008ec）/ run-checks 挂载 McpServer 214→215（89b1890）/ build-mcp 前置条件如实化——out/ 预填充守卫+exit 2（5d20e24）/ CHANGELOG + 本台账登记（本提交，Phase 2 同款不列自身哈希）。
- 背景结案：R7=T4.1（MCP server）、R8=T3.1（拆分，H7 三门禁+双比对等价验收）、R9=T1.1（assertContrast）、R10=T1.2（渲染冒烟）、四点六#1=T3.2（三缺口）、#2/#3/#4=T2（工具健壮性）、#5=T4.2（pom excludes）、#6=T1.3（计数口径）；#7 GBK mojibake 裁定不改（显示性、UTF-8 终端正常，避免 215 项标签大 diff）；「api-checklist 低优先补页」留 Phase 4。
- 门禁证据（all-gates.bat 三段全绿，exit 0，总耗时约 625s）：[1/3] build——BUILD OK + 组件自检链全过 + DocSnippetCheck OK（133 篇文档）+ CatalogGen verify OK（3 files）+ SampleCodeCheck OK（24 示例片段、31 签名、24 段样本编译）；[2/3] run-checks——ALL 215 CHECKS PASSED（含 [76] ComponentShowcase 渲染冒烟 129 面板全构建成功与 [215] McpServer selfCheck tools=7；Throttler 无抖动，一次全绿）；[3/3] run-tests——JUnit OK (117 tests) + ALL DATA-LAYER TESTS PASSED。

## Agent-Ready Phase 4（P3）：PageSchema + SchemaRunner + 影响面反查 + MCP 双工具（2026-10-30）✅

- [x] 批次（12 提交）：实施计划（caaf36a）/ PageSchema——封闭词汇表页面 schema（schemaVersion:1，shell/区块两层），validate 严格校验错误逐路径回喂不抛、build→组件树、toJson 规范化往返 + 快照白名单防漂移断言双向化与计数勘误，PageSchemaTest JUnit 17 例 117→134（7bda640、faa54b1）/ SchemaRunner——schema 直出窗口（EDT JFrame 封顶 1280×800）与离屏 PNG 双模式，tmpdir 白名单三态+快照失败降级，--png 渲染失败 exit 1 对齐契约，W1 授权 buildShell form 宿主位 GridBagLayout 居中（adb949a、cb7bdc1）/ ImpactTool——import 静态扫描影响面反查，direct 双口径（import 精确+同包词边界）、AstButton direct=57（7c672fe）/ MCP page_preview+impact 两工具 7→9 + 缺必填键 -32602 迁移（required 与 inputSchema 同源）、page_preview 非法 failures 回喂不抛、build-mcp 刷新编译清单（f4fefeb）/ luminance/contrastRatio 收敛 ElementTheme 单实现——七组件路径纯等价（f31f3c4）/ page-schema 契约文档——面向 LLM 的页面生成 prompt 模板，134 篇（71b044f）/ Ruling 19——page_preview tier 修正 tmp_write（按 tier 分类学自身定义，be05803）/ run-checks 挂载 PageSchema/SchemaRunner/ImpactTool 自检 215→218（4528667）/ CHANGELOG + 本台账登记（本提交，Phase 3 同款不列自身哈希）。
- 背景结案：R11=PageSchema+SchemaRunner、N1=SchemaRunner 窗口模式、R12=ImpactTool、D2 MCP 化=page_preview/impact 两工具、四点七③=ImpactTool、四点七①=luminance 收敛+page-schema 文档；四点七②（发版检查单）与④（Throttler 偶发抖动）不属代码阶段——留发版时处理。已知边界：shell 不嵌套（v1）；form 复用 DynamicFormSchema 不扩词汇；api-checklist 低优先补页挂账 Phase 5+/按需。
- 门禁证据（all-gates.bat 三段全绿，exit 0）：[1/3] build——BUILD OK + 组件自检链全过 + DocSnippetCheck OK（134 篇文档）+ CatalogGen verify OK（3 files）+ SampleCodeCheck OK（24 示例片段、31 签名、24 段样本编译）；[2/3] run-checks——ALL 218 CHECKS PASSED（新项 [216] PageSchema / [217] SchemaRunner / [218] ImpactTool 全过；[215] McpServer selfCheck tools=9 覆盖两新工具断言；Throttler 无抖动，一次全绿）；[3/3] run-tests——JUnit OK (134 tests) + ALL DATA-LAYER TESTS PASSED。

## 遗留清偿批次：四点八全量 + 四点六尾项 + 四点七检查项（2026-10-30）✅

- [x] 批次（5 提交）：docs 勘误三处——page-schema crud 词汇表 key 标注（trend 同款）+ exit 2 档 --out 白名单 + CHANGELOG Phase 4 trend 措辞（bc51975）/ PageSchema unmodifiable→allowedKeys 改名 + form fields 缺失/非数组分报（JUnit +1 例 134→135）+ 渲染根因分类 classifyRenderError 三处收敛（ec8e78a）/ 13 内部件补页并入目录 count 121→134 + api-checklist 三处待补清零（f0ecaec）/ 四点七#2 实测 SERVER_VERSION=pom 1.9.2 一致、javadoc jar 核验留发版期（e643511 空提交登记）/ CHANGELOG + 本台账登记（本提交，Phase 4 同款不列自身哈希）。
- 背景结案：四点八 #1-#6 全清；四点六尾项（EXCLUDED 内部件 5 件 + 布局族 7 件补页）清；四点七#2 当下可验项完成。13 件 selfCheck 逐项 grep 核实均已在 run-checks.bat 清单（[4]/[7]/[72]-[74]/[123]-[128]/[130]/[157]），无补行、TOTAL 218 不变。
- 门禁证据：DocSnippetCheck OK（147 篇文档）；CatalogGen --selfcheck/--verify/生成三绿（count 121→134，[213] CatalogTool selfCheck 亦以 134 通过）；run-tests——JUnit OK (135 tests)；run-checks——ALL 218 CHECKS PASSED。

## 1.10.0 发版（2026-10-30）✅

- 版本面 5 处 bump：pom `<version>` 1.9.2→1.10.0 / scm `<tag>` v1.10.0 / `<api.diff.baseline>` 1.10.0 / McpServer SERVER_VERSION "1.10.0" / README Maven 坐标。CHANGELOG 定版：[未发布]→[1.10.0] —— 2026-10-30，顶部新开空 [未发布] 段，段末补定版说明条（发布物口径统一：package-jar.bat 验收语义排除 demo/agent 包；PageSchema 为本版新增公共 API；Agent-Ready 四阶段工具链与文档体系全部入版）。tag v1.10.0 由控制器打（本会话不打 tag 不合并不推送）。
- 验证证据：① all-gates.bat 三段全绿（exit 0）——ALL 218 CHECKS PASSED + JUnit OK (135 tests) + ALL DATA-LAYER TESTS PASSED + DocSnippetCheck OK（147 篇文档）；② package-jar.bat——Packaging OK: dist\swing-element-ui-1.10.0.jar (3763522 bytes)，验收段过（jar 无 Test/demo/agent 类 + ThemeManager/AstTag/AstQrCode 三冒烟自检）；③ jar 反向检查 + mcp 复验——composite/PageSchema 条目 3（≥1）、/(demo|agent)/ 条目 0、MANIFEST Implementation/Specification-Version 双 1.10.0；mcp-server build-mcp 重编译 Build OK + `--selfcheck` OK（tools=9）。
