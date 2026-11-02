# AI 组件族（1.11.0）+ Maven Central 管道修复 —— 设计稿

日期：2026-11-02 · 状态：已确认（用户认可两部分设计） · 前置：反馈批次（131dcd6）已合入

---

## Part A：Maven Central 管道修复（先行，独立执行）

### 背景

`io.github.Liuxiaocy:swing-element-ui` 三处全空（repo1 目录 404 / `io/github/` 列表无 / search.maven.org numFound=0）。2026-10-28 的 1.9.1 bundle 上传成功 ≠ 发布成功——最可能停在 VALIDATED 未点 Publish，或校验失败被 DROPPED。Central 内容不可变，真发布过不可能消失。

### 步骤

1. **[用户操作]** 登录 central.sonatype.com：
   - Bundles/Publishing 页查 10-28 bundle 的终态与原因（DROPPED 会给原因：签名/校验和/坐标/命名空间）
   - 确认命名空间 `io.github.Liuxiaocy` 为 Verified（GitHub 账号关联有效）
2. **重打 1.10.0 bundle**（本机无 mvn，沿用 manual-deploy 流程）：
   - 产物：`swing-element-ui-1.10.0.jar` + `-sources.jar` + `-javadoc.jar` + `pom.xml`
   - 全部 GPG detach-sign（loopback pinentry 已配置）+ sha1/md5 校验和
   - zip 结构 `io/github/Liuxiaocy/swing-element-ui/1.10.0/`（直根，无 manual-deploy 前缀——上次的坑）
   - 发布物口径：排除 demo/agent 包（与 package-jar.bat 一致）
3. **上传**：portal 手工拖拽（首选）或 API token
4. **验证闭环**：portal 状态 RELEASED → 等同步 → `curl repo1.maven.org/.../maven-metadata.xml` 200 → CHANGELOG 登记

### 验收

- `repo1.maven.org/maven2/io/github/Liuxiaocy/swing-element-ui/maven-metadata.xml` HTTP 200，latestVersion=1.10.0
- 任一空项目 `mvn dependency:get` 或 curl 拉 jar 成功

---

## Part B：AI 组件族四件（org.swelement.ui，目标版本 1.11.0）

### B1. AstTypewriter —— 流式打字机文本

自绘显示件（extends AstDisplayComponent）：流式文本 + 打字中光标闪烁。

```java
public class AstTypewriter extends AstDisplayComponent {
    public void append(String chunk);        // 追加流式片段；任意线程可调（内部 invokeLater 落 EDT）；null/空串忽略
    public void complete();                  // 结束流式：光标停闪、触发完成回调；幂等
    public boolean isStreaming();            // append 后未 complete 即 true
    public void setText(String text);        // 整段重置（回到非流式态）
    public String getText();
    public void addCompletionListener(Runnable r);   // complete() 时 EDT 回调；WeakListenerList 弱引用
    public void setTypingCaretEnabled(boolean b);    // 光标闪烁开关（默认 true）
}
```

- **绘制**：CJK 友好折行（复用 AstTimeline wrapDesc 算法模式），末尾闪烁竖线光标（`animFast` 周期，Animator 通道 `caret`，0↔1 方波）；complete 后光标消失
- **尺寸**：preferred = 全文折行高 + insets；宽度由容器定（JLabel 语义）
- **动画禁用**：`Animator.isAnimationsEnabled()==false` 时光标常显（不闪）
- 对比度：textPrimary @ fillBlank；光标 textPrimary

### B2. AstMarkdown —— 零依赖 markdown 渲染

组合件（extends AstAbstractComponent，内持 JTextPane + StyledDocument，编辑关闭、自动换行）。

```java
public class AstMarkdown extends AstAbstractComponent {
    public void setMarkdown(String md);      // 解析并渲染；null 清空
    public String getMarkdown();             // 原文返回
    public int getBlockCount();              // 块数（标题/段落/代码块/列表组/引用/HR 各计 1；selfCheck 用）
}
```

- **解析**：手写两级 parser（与 MiniJson 同哲学，零依赖）：
  - 块级：`#`~`######` 标题、``` 围栏代码块、`-`/`*` 与 `1.` 列表（不嵌套）、`>` 引用、`---` HR、空行分段
  - 内联：`**粗**`、`*斜*`、`` `行内码` ``、`[文字](url)`（链接只改色+下划线，点击回调 `addLinkListener(BiConsumer<String,String>)` v1 可选不做——YAGNI，v1 仅样式）
- **主题映射**：textPrimary/textRegular/primary（链接与行内码前景）/fillLight（代码块与行内码底）/borderBase（引用左边条与 HR）→ Style 常量；**监听 ThemeManager.ThemeChangeListener 热切重应用**（removeNotify 时移除监听）
- **高度**：JTextPane preferred 自适应；置于 JScrollPane 由消费方决定
- 对比度：所有文字/底组合断言（代码块 textRegular@fillLight、链接 primary@fillBlank 等）

### B3. AstChatList —— chat 气泡列表

自绘容器件（extends AstAbstractComponent）。

```java
public class AstChatList extends AstAbstractComponent {
    public enum Role { USER, ASSISTANT }
    public AstChatList addMessage(Role role, String text);       // 追加完整消息（markdown 终渲）
    public AstChatList beginStreaming();                          // 追加空 assistant 气泡进入流式态
    public AstChatList appendStreaming(String chunk);            // 任意线程；流式期间纯文本即时上屏
    public AstChatList endStreaming();                            // 末气泡转 markdown 终渲；幂等于无流式时 no-op
    public boolean isStreaming();
    public int getMessageCount();
}
```

- **布局**：单列垂直；USER 右对齐（primary 淡底 primaryLight/10% 或 fillLight——按对比度裁定）、ASSISTANT 左对齐（fillBase + borderBase 描边）；气泡最大宽 = min(容器宽×75%, 560)；行间距 Space.MD
- **流式性能**：流式气泡内嵌 AstTypewriter（文本 + 闪烁光标即时上屏，不逐 chunk 重渲 markdown），endStreaming 换装 AstMarkdown 一次终渲——O(chunk) 追加而非 O(n) 重排
- **自动滚底**：append 时若滚动条已在底部（或距底 < 40px）则 scrollRectToVisible 贴底；用户上翻则不扰
- **内容渲染**：气泡内嵌 AstMarkdown（assistant）/纯文本（user）
- 对比度：两角色气泡 文字@底 断言

### B4. AstModelStatus —— 模型推理状态指示器

自绘单行件（extends AstDisplayComponent；高度走 Density 控件档：紧凑 24 / 默认 28 / 宽松 38——与全库控件同律）。

```java
public class AstModelStatus extends AstDisplayComponent {
    public enum State { IDLE, THINKING, STREAMING, DONE, ERROR }
    public void setState(State s);
    public State getState();
    public void updateTokens(int totalTokens);   // STREAMING 态累计 token 数；自动算 tok/s 与耗时（自进入 STREAMING 起表）
    public int getTokenCount();
}
```

- **视觉**：IDLE 灰点；THINKING 三点弹跳（Animator 循环，相位错开 1/3 周期）+「思考中…」；STREAMING 实心 primary 点 + `N tok · X.X tok/s · MM:SS`；DONE ✓（success）+ 终值摘要常显；ERROR ✗（danger）+ 重试提示文案
- **计时**：STREAMING 进入时刻起 elapsed，DONE 定格终值；THINKING 时长并入「思考 X.Xs」摘要（DONE 态显示）
- i18n：`model.status.thinking / streaming / done / error` 等键入三语言包（zh 基础/en/ja）
- 对比度：五状态 文字@底 断言（动画帧取静态代表帧：THINKING 取三点均在上位）

### 通用约束（四件同守）

- 零运行时依赖、JDK 8 语法、`java -ea` selfCheck 全断言过
- 所有颜色/间距/字体/动画时长走主题 token，禁止硬编码
- 任意线程 API 内部落 EDT；removeNotify 清监听/停动画（防泄漏）
- WCAG 2.1 AA ≥4.5:1 全状态断言（ElementTheme.assertContrast）

### 集成清单（每件，既有流水线）

1. `src/org/swelement/ui/Ast*.java` + selfCheck
2. `docs/components/<name>.md`（示例过 DocSnippetCheck 真编译）
3. showcase 演示页（showcase 包 + ShowcaseRegistry + EXPECTED_COMPONENTS + CODE_SAMPLE）
4. i18n 键三包 + AstMessages.DEFAULTS 同步
5. run-checks.bat 项 + CatalogGen 刷新（135→139）
6. README 组件族提及（如需）

### 验收

- 门禁 219→223 全绿（bat 清单命令 231→239：每件 javac+java 两行）
- `render(target="markdown")` / `render(target="chatlist")` 等 MCP 离屏渲染可用
- demo 里四件可见可交互（打字机流式、chat 发消息、markdown 样例、状态切换）
- 1.11.0 版本面 bump + CHANGELOG 定版 + 按管道（Part A 已验通）发布

### 明确不做（v1）

- markdown 表格/图片/嵌套列表/HTML 内联
- chat 头像、消息时间戳、多会话、输入框联动（AstInput 现成，消费方自行组合）
- 打字机自动匀速 typeAll（流式节奏由 LLM chunk 到达节奏决定）
- markdown 链接点击回调
