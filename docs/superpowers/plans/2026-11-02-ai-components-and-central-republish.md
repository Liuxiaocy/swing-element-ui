# AI 组件族（1.11.0）+ Maven Central 管道修复 —— 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 修复 Maven Central 发布管道（1.10.0 上线）并交付 AI 组件族四件（AstTypewriter/AstMarkdown/AstChatList/AstModelStatus），以 1.11.0 发版。

**Architecture:** Part A 用可复用的 `tools/make-central-bundle.py`（javac/javadoc/gpg/zipfile 手动路径，D25 教训固化）重建发布管道；Part B 四组件按库内既有流水线（组件+selfCheck → 文档页 → bat 项 → CatalogGen → showcase → i18n）逐件落地，AstChatList 组合 AstTypewriter（流式）与 AstMarkdown（终渲）。

**Tech Stack:** JDK 8 Swing、零第三方依赖、java -ea selfCheck、GnuPG（loopback）、Python 3（zipfile）。

**Spec:** `docs/superpowers/specs/2026-11-02-ai-components-and-central-republish-design.md`

## Global Constraints

- JDK 8 语法（无 var/lambda 以外的更高版本特性）、零运行时依赖
- 所有颜色/间距/字体/动画时长走主题 token（`theme().getXxx()`），禁止硬编码色值
- 全状态 WCAG 2.1 AA ≥4.5:1 断言（`ElementTheme.assertContrast`）
- 任意线程 API 内部 `invokeLater` 落 EDT；`removeNotify` 停动画/移除监听
- `.bat` 文件保持 ASCII 注释；Python 脚本写文件注意 CRLF（bat 场景）
- selfCheck 命令：`"/c/Program Files/Java/jdk1.8.0_311/bin/java" -ea -cp out <FQCN>`
- 每任务独立 commit，消息格式跟随仓库惯例（`feat(ui): ...`）

---

### Task A1: Central 诊断 + 可复用 bundle 构建器 + 1.10.0 上线

**Files:**
- Create: `tools/make-central-bundle.py`
- Modify: `docs/decision-log.md`（D26 记录诊断结论）
- Modify: `README.md`（发布状态行，视结果）

**Interfaces:**
- Produces: `python tools/make-central-bundle.py` → `dist/central-bundle.zip`（结构 `io/github/Liuxiaocy/swing-element-ui/<ver>/`，含 jar/sources/javadoc/pom 各自 `.asc`+`.md5`+`.sha1`）；版本号从 pom.xml 解析（与 package-jar.bat 同法）

- [ ] **Step 1: [用户网关] portal 诊断**——用户登录 central.sonatype.com 报告：①10-28 bundle 终态（DROPPED 原因 / VALIDATED 未发布 / 不存在）②命名空间 `io.github.Liuxiaocy` 是否 Verified。结论记入 decision-log D26。**若 DROPPED 原因指向产物缺陷，先修产物再继续；若仅"未点 Publish"，走 Step 2-6。**
- [ ] **Step 2: 运行 `package-jar.bat`** 产出 `dist/swing-element-ui-1.10.0.jar`（验收段内置：无 demo/agent/test 类、三个冒烟 selfCheck 过）
- [ ] **Step 3: 写 `tools/make-central-bundle.py`**（完整逻辑，非伪码）：
  1. `VER` 从 pom.xml 解析（`<version>` 4 空格缩进行）
  2. sources jar：`jar cf dist/swing-element-ui-$VER-sources.jar @清单`——清单 = package-jar.bat 同口径源文件列表（排除 demo/agent/test）
  3. javadoc jar：`javadoc -encoding UTF-8 -charset UTF-8 -d dist/javadoc -quiet @清单` → `jar cf ...-javadoc.jar -C dist/javadoc .`（javadoc 失败重试加 `-Xdoclint:none`）
  4. GPG：对 4 主件（jar/sources/javadoc/pom）逐个 `gpg --detach-sign --armor --pinentry-mode loopback --local-user <key>` 产 `.asc`（keyid 从 `gpg --list-secret-keys --keyid-format short` 取首个；passphrase 走 gpg-agent 缓存，失败则提示人工输入）
  5. 校验和：每主件与其 `.asc` 各生成 `.md5` + `.sha1`
  6. zipfile 打包：`io/github/Liuxiaocy/swing-element-ui/$VER/` 直根（D25 教训 4），排除 `.locks`
  7. 自检：解压回读清单断言（无前缀目录、件数 = 4×4=16、无 .locks）
- [ ] **Step 4: 本地验证 bundle**——`python tools/make-central-bundle.py` + `unzip -l dist/central-bundle.zip` 人工核对路径；`gpg --verify` 任一 asc
- [ ] **Step 5: [用户操作] 上传发布**——portal 手工拖拽 `dist/central-bundle.zip` → 等校验 → 状态 VALIDATED → **点 Publish** → RELEASED
- [ ] **Step 6: 公网验证闭环**——同步后（约 10-30 分钟，search 索引可慢至小时级）：
  ```bash
  curl -s -o /dev/null -w "%{http_code}" https://repo1.maven.org/maven2/io/github/Liuxiaocy/swing-element-ui/maven-metadata.xml   # 期望 200
  curl -s https://repo1.maven.org/maven2/io/github/Liuxiaocy/swing-element-ui/1.10.0/swing-element-ui-1.10.0.jar -o /tmp/x.jar && ls -la /tmp/x.jar
  ```
- [ ] **Step 7: 登记 + commit**——README 发布状态行、decision-log D26（诊断结论 + 本次结果）、CHANGELOG 未发布段补 Central 1.10.0 上线条目 → `git commit -m "build(central): 发布管道修复——bundle 构建器 + 1.10.0 上线"`

---

### Task B1: AstTypewriter 流式打字机

**Files:**
- Create: `src/org/swelement/ui/AstTypewriter.java`
- Create: `docs/components/typewriter.md`
- Modify: `run-checks.bat`（新项 220/223；分母 219→223 全量 bump）

**Interfaces:**
- Consumes: `AstDisplayComponent`、`Animator`（实例 `new Animator(cycleMs, Easing, Listener)` + goLoop，AstLoading 模式）、AstTimeline 折行算法模式
- Produces（B3 依赖）: `append(String)`/`complete()`/`isStreaming()`/`setText(String)`/`getText()`/`addCompletionListener(Runnable)`/`setTypingCaretEnabled(boolean)`

- [ ] **Step 1: RED——写骨架 + selfCheck**（类先建：字段/方法签名齐全、方法体为最小桩——append 空实现、isStreaming 返 false、paint 只画底色），selfCheck 断言全量：
  ```java
  // ① 基础态：setText("你好") → getText 相等、isStreaming()==false
  // ② 流式：append(" Hel") → isStreaming()==true；complete() → false；幂等：再 complete() 不炸
  // ③ 完成回调：AtomicInteger fired；complete() 后 EDT 上 fired==1（AwaitUtil.edtAwait 等回调落地）
  // ④ append(null)/append("") 不炸不改文
  // ⑤ 线程安全：非 EDT 线程 append 100 次后 EDT 等待文本长度正确（edtAwait）
  // ⑥ preferred 高度：长文（含 \n）折行后 preferred.height > 单行高；宽度 = 构造给定/容器
  // ⑦ 离屏绘制：440×preferred 高 paint 不炸；对比度断言 assertContrast(textPrimary, fillBlank)
  // ⑧ 动画禁用回归：Animator.setAnimationsEnabled(false) 下 paint 不炸、isStreaming 语义不变（finally 恢复）
  ```
  运行 → 预期 RED（①②③⑤⑥ 断言失败）
- [ ] **Step 2: GREEN——实现**：`StringBuilder buf` + `boolean streaming`；`append` 内 `invokeLater`（EDT 直行）；折行缓存（宽+主题+文本为 key，复用 AstTimeline.wrapDesc 的逐字折行）；paint：逐行 drawString + streaming 且 caretEnabled 时末尾画 `2px 宽 textPrimary 竖线`（Animator 通道 caret，0↔1 方波驱动 repaint 脏区=末行）；`getPreferredSize` 按折行数×行高+insets；`removeNotify` 停动画通道；`addCompletionListener` 用 `WeakListenerList<Runnable>`。逐条跑到 selfCheck OK
- [ ] **Step 3: 文档页**——`docs/components/typewriter.md`（用法示例过 DocSnippetCheck：import + 变量声明齐全）→ `java -cp out DocSnippetCheck .` 过
- [ ] **Step 4: bat 注册 + CatalogGen**——run-checks.bat 尾部仿 AstScrollBarUI 三行（javac+java+TOTAL）+ 全量 `/223]` bump（Python CRLF 脚本，参照 88de7674 前次做法）；`java -cp out CatalogGen`；`--single org.swelement.ui.AstTypewriter` 绿
- [ ] **Step 5: commit** `feat(ui): AstTypewriter 流式打字机文本（AI 组件族 1/4）`

---

### Task B2: AstMarkdown 渲染器

**Files:**
- Create: `src/org/swelement/ui/AstMarkdown.java`
- Create: `docs/components/markdown.md`
- Modify: `run-checks.bat`（项 221/223）

**Interfaces:**
- Consumes: `AstAbstractComponent`、`ThemeManager.addThemeChangeListener/removeThemeChangeListener`（嵌套接口 `ThemeManager.ThemeChangeListener`，`themeChanged(Theme,Theme)`）
- Produces（B3 依赖）: `setMarkdown(String)`/`getMarkdown()`/`getBlockCount()`；内部 `MarkdownDoc parse(String)`（static、包内可见）

- [ ] **Step 1: RED——骨架（JTextPane 装好、setMarkdown 空桩）+ selfCheck**：
  ```java
  // ① 解析计数："# T\n\ntext **b** `c` [l](u)\n\n```java\ncode\n```\n\n- a\n- b\n\n1. x\n\n> q\n\n---\n"
  //    → getBlockCount()==7（标题/段落/代码块/无序组/有序组/引用/HR）；getMarkdown() 原文相等
  // ② setMarkdown(null) 清空：getBlockCount()==0
  // ③ StyledDocument 内容断言：粗体段 CharacterAttribute Bold==true；行内码背景==fillLight；
  //    链接前景==primary；标题字号 > 正文字号（font size 比较）
  // ④ 代码块：段落背景 fillLight、字体 mono（font family 断言）
  // ⑤ 引用：左缩进 > 0（LeftIndent attribute）
  // ⑥ 主题热切：append 后切 element-dark → 等待（edtAwait）→ getCharacterAttribute 前景色已变暗色值；切回（finally）
  // ⑦ removeNotify 后主题监听已移除（包内可见的 listenerCount()==0 或等价断言）
  // ⑧ 对比度：textPrimary@fillBlank、textRegular@fillLight（代码块）逐对 assertContrast
  // ⑨ 非法/边界：只有```未闭合、空串、纯空白 → 不炸，计数合理
  ```
  运行 → RED
- [ ] **Step 2: GREEN——实现**：内持 `JTextPane`（`setEditable(false)`、透明底、`setContentType("text/plain")` 后手动 build StyledDocument）；块级解析器（逐行状态机：围栏```/标题#/列表-/1./引用>/HR---/空行分段）；内联解析器（单遍扫描 `**`*` `` `[`(`四 token，产物为 (text,attr) 段序列）；块→paragraph 插入（StyleConstants：Bold/Italic/Foreground/Background/FontSize/FontFamily/LeftIndent/SpaceAbove/SpaceBelow 全走 token：标题字号=base+2/1 档、段距 Space.SM、代码 mono=getFontMono 或 UIManager 无依赖等价）；主题监听→全量重渲（保存原文重调 setMarkdown）；`removeNotify` 移除监听。跑到 OK
- [ ] **Step 3: 文档页 markdown.md（示例过编译）→ DocSnippetCheck 过**
- [ ] **Step 4: bat 项 + CatalogGen + --single 绿**
- [ ] **Step 5: commit** `feat(ui): AstMarkdown 零依赖 markdown 渲染（AI 组件族 2/4，JTextPane 组合）`

---

### Task B3: AstChatList 气泡列表

**Files:**
- Create: `src/org/swelement/ui/AstChatList.java`
- Create: `docs/components/chatlist.md`
- Modify: `run-checks.bat`（项 222/223）

**Interfaces:**
- Consumes: B1 `AstTypewriter`（流式气泡内容件）、B2 `AstMarkdown`（终渲）、`Space.MD`、`AstScrollBarUI.install`（demo 用，组件不强依赖）
- Produces: `enum Role { USER, ASSISTANT }`；`addMessage(Role,String)`/`beginStreaming()`/`appendStreaming(String)`/`endStreaming()`/`isStreaming()`/`getMessageCount()`

- [ ] **Step 1: RED——骨架 + selfCheck**：
  ```java
  // ① addMessage×2（USER/ASSISTANT）→ getMessageCount()==2；preferred.height > 0 且随消息增长
  // ② 角色布局：setSize(500,·) doLayout 后——USER 气泡右缘==容器右-insets、ASSISTANT 左缘==insets.left
  // ③ 气泡宽上限：长文 USER 气泡宽 <= 500*0.75+1
  // ④ 流式：beginStreaming() → isStreaming()==true、getMessageCount 增 1；appendStreaming("abc")×3 
  //    → EDT 等待后末气泡内 AstTypewriter getText()=="abcabcabc"；endStreaming() → isStreaming()==false
  //    且末气泡内容件已是 AstMarkdown（instanceof 断言，组件树遍历）
  // ⑤ endStreaming 无流式时 no-op 不炸；beginStreaming 连续两次 = 追加两个流式气泡（第二个为活跃）
  // ⑥ 任意线程：非 EDT appendStreaming 后 edtAwait 文本正确
  // ⑦ 离屏：500×preferred paint 不炸；USER/ASSISTANT 气泡底色像素采样断言非纯白（深浅主题各一次，finally 恢复）
  // ⑧ 对比度：USER 文字@USER 气泡底、ASSISTANT textPrimary@fillBase 逐对断言（USER 底色按实现裁定 primaryLight 或 fillLight，以达标者为准并在 javadoc 注明）
  ```
  运行 → RED
- [ ] **Step 2: GREEN——实现**：内部 `List<Entry{Role role, JComponent content, int heightCache}>`；`setLayout(null)` + 自管 `doLayout`（y 累进 + Space.MD 行距；气泡 x/宽按角色与 75% 上限；内容件 setBounds 后 `doLayout` 透传）；USER 内容=纯文本自绘小面板（或 AstStyledLabel——选库内现件）；ASSISTANT 终渲=AstMarkdown；流式=AstTypewriter 包在 ASSISTANT 气泡；append 系 API invokeLater；贴底滚：组件在 JScrollPane 内时 `scrollRectToVisible(末气泡 bounds)` 仅当原视口底距 <40px（读 `getParent` 链上的 scrollpane viewport）；preferred=逐气泡 preferred 累进。跑到 OK
- [ ] **Step 3: 文档页 chatlist.md → DocSnippetCheck 过**
- [ ] **Step 4: bat 项 + CatalogGen + --single 绿**
- [ ] **Step 5: commit** `feat(ui): AstChatList 聊天气泡列表（AI 组件族 3/4，流式 Typewriter→终渲 Markdown）`

---

### Task B4: AstModelStatus 推理状态指示器

**Files:**
- Create: `src/org/swelement/ui/AstModelStatus.java`
- Create: `docs/components/modelstatus.md`
- Modify: `src/org/swelement/resources/messages.properties` + `messages_en.properties` + `messages_zh_CN.properties`（`messages_ja.properties` 若存在同步）+ `AstMessages.DEFAULTS`
- Modify: `run-checks.bat`（项 223/223）

**Interfaces:**
- Consumes: Density 控件高（`ThemeManager.getDensity()`，紧凑 24/默认 28/宽松 38——以 Density 类实际 API 为准，实现时核对 `core/theme/Density.java`）、Animator 循环
- Produces: `enum State { IDLE, THINKING, STREAMING, DONE, ERROR }`；`setState(State)`/`getState()`/`updateTokens(int)`/`getTokenCount()`

- [ ] **Step 1: RED——骨架 + selfCheck**：
  ```java
  // ① 初态 IDLE；setState(STREAMING) 可读回；null state 抛 IAE
  // ② 高度走 Density：preferred.height == 当前 Density 控件小档（与 AstTag 等单行件同口径，核对后写死期望值）
  // ③ 计时：setState(STREAMING) 后 updateTokens(50) → getTokenCount()==50；
  //    setState(DONE) 后再 updateTokens 不改计数
  // ④ tok/s 显示串：STREAMING 且 elapsed>200ms 后文本含 "tok"（i18n 串渲染进 paint 前的 formatStats 包内可见方法直测）
  // ⑤ THINKING 时长并入 DONE 摘要：THINKING→等 250ms →STREAMING→DONE 后摘要串包含思考秒数
  // ⑥ 离屏：五状态各 paint 不炸（400×preferred）
  // ⑦ 对比度：五状态 文字色@fillBlank 逐对 assertContrast（DONE 用 success、ERROR 用 danger、STREAMING 点 primary）
  // ⑧ 动画禁用：setAnimationsEnabled(false) 下 THINKING paint 不炸（finally 恢复）
  // ⑨ i18n：AstMessages.get("model.status.thinking") 非 key 原样回显（三包键齐）
  ```
  运行 → RED
- [ ] **Step 2: GREEN——实现**：单行自绘——左 10px 状态点/三点（THINKING：Animator 单通道 0..1 循环，三点相位 0/1/3/2/3 周期错开、竖直偏移 sin）；右文案（i18n：thinking=思考中…/streaming=生成中/done=完成/error=出错，zh 基础包 + en + zh_CN + ja 若在）；STREAMING 行=`N tok · rate tok/s · MM:SS`（进入时刻起 System.nanoTime 差，Animator 或 Swing Timer 500ms repaint）；DONE 定格并显示「思考 X.Xs」前缀；removeNotify 停表。i18n 键同步 `AstMessages.DEFAULTS`（三包 + DEFAULTS 四源，参照 demo.mentions 批次做法）。跑到 OK
- [ ] **Step 3: 文档页 modelstatus.md → DocSnippetCheck 过**
- [ ] **Step 4: bat 项 + CatalogGen + --single 绿**
- [ ] **Step 5: commit** `feat(ui): AstModelStatus 模型推理状态指示器（AI 组件族 4/4）+ i18n 键三包`

---

### Task B5: 四件 Showcase 演示 + 目录刷新

**Files:**
- Modify: `src/org/swelement/demo/showcase/FeedbackPages.java`（AstModelStatus、AstTypewriter）与 `DataPages.java` 或 `OtherPages.java`（AstMarkdown、AstChatList——按分类语义落位，执行时看两文件内既有 reg 序列选最贴近页）
- Modify: `src/org/swelement/demo/ComponentShowcase.java`（EXPECTED_COMPONENTS 追加 4 名）
- Modify: `src/org/swelement/resources/messages*.properties`（demo.component.* 4 组 + demo.<name>.section/hint 4 组，三包同步 + DEFAULTS）
- Modify: `docs/generated/components.json`（CatalogGen 重跑）

**Interfaces:**
- Consumes: B1-B4 四组件公共 API
- Produces: demo 可见可交互四页；registry 条目 +4

- [ ] **Step 1: 写四个工厂**（ShowcaseKit.reg 同款，参照 FeedbackPages 现有条目格式）：
  - Typewriter：SwingWorker 200ms 间隔 append 预置句子，展示流式+光标；按钮触发 complete
  - Markdown：setMarkdown 预置多语法样例串（与 selfCheck 同素材）
  - ChatList：begin/append/end 模拟序列 + USER 消息按钮（AstInput 现成组件组合）
  - ModelStatus：五状态按钮组切换 + SwingWorker 喂 token
- [ ] **Step 2: EXPECTED_COMPONENTS + i18n 键**（四源同步：properties×3/4 + DEFAULTS）
- [ ] **Step 3: 验证**——`java -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck`（demo 矩阵 + 渲染冒烟全过）；`java -cp out CatalogGen`；手动跑 run-demo.bat 人工过四页
- [ ] **Step 4: commit** `feat(demo): AI 组件族四件 Showcase 演示页 + EXPECTED/i18n/目录`

---

### Task B6: 全链验收 + 1.11.0 发版 + Central 发布

**Files:**
- Modify: `pom.xml`（1.10.0→1.11.0）、`src/org/swelement/mcp/McpServer.java`（SERVER_VERSION 同步）、`README.md`（版本面 + 组件族提及）、`CHANGELOG.md`（1.11.0 定版）、`docs/api-baseline` 或 japicmp 基线（若仓库有此机制，执行时核对）
- Modify: `docs/tutorial/12-faq.md`（AI 组件族缺口 → ✅fixed）

- [ ] **Step 1: MCP 渲染探针**——`java -cp out org.swelement.agent.UiRenderTool org.swelement.ui.AstMarkdown` / AstChatList / AstTypewriter / AstModelStatus 四跑全 `{ok:true}`（AstChatList 若因构造需数据红，走 `--example AstChatList`）
- [ ] **Step 2: 全链门禁**——`python tools/run-checks.py all` 全绿（bat 清单命令 239 条）
- [ ] **Step 3: 版本面**——pom/SERVER_VERSION/README/CHANGELOG 1.11.0；FAQ 标 fixed；离线 HTML 重生成（`python docs/generate-offline.py`）
- [ ] **Step 4: commit** `chore(release): 1.11.0 AI 组件族发版——Typewriter/Markdown/ChatList/ModelStatus`
- [ ] **Step 5: [用户操作] Central 发布 1.11.0**——`python tools/make-central-bundle.py` → portal 上传 → Publish → curl 验证 200（A1 已验通的管道）
- [ ] **Step 6: 收尾登记**——CHANGELOG 补发布结果；`git commit -m "docs: 1.11.0 Central 上线登记"`；推送 origin

---

## Self-Review 记录

- **Spec 覆盖**：Part A 步骤 1-4 ↔ Task A1；四组件 ↔ B1-B4；集成清单（selfCheck/文档/showcase/i18n/bat/CatalogGen）↔ 各任务 Step + B5；验收（门禁 223 项/239 命令、MCP render、demo、1.11.0 发版）↔ B6 ✓
- **占位符扫描**：B3 USER 气泡底色"以达标者裁定"为 spec 既定决策规则（非占位）；B4 Density 高度"以 Density.java 实际 API 为准"——执行时核对，两者均有明确裁定路径 ✓
- **类型一致性**：B1 `append/complete/isStreaming/setText/getText/addCompletionListener(Runnable)` 与 B3 消费一致；B2 `setMarkdown/getMarkdown/getBlockCount` 与 B3 终渲一致；四组件 State/Role 枚举名一致 ✓
