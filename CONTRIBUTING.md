# 贡献指南

面向本仓库贡献者的环境、流程与硬性约定。组件库使用方请看 [README](README.md) 与[入门指南](docs/framework/getting-started.md)。

## 环境要求

- **JDK 1.8 定向**：脚本按 JAVA8_HOME → JAVA8 → JAVA_HOME（须为 JDK 8）→ %ProgramFiles%\Java\jdk1.8*（也扫 ProgramFiles(x86)）的顺序找 JDK 8，都找不到则回退 PATH 上的 javac/java（高版本 JDK 编译时自动加 --release 8 兜底）。bat 与 Python 脚本共用同一条探测链（tools/jdk8.bat、tools/run-checks.py 的 find_java）。
- **零第三方依赖**：纯 JDK 标准库；不引入任何外部 jar。
- 构建与自检入口是 bat 脚本；跨平台等价入口是 `python tools/run-checks.py`（macOS/Linux 用 `python3`）。IntelliJ IDEA 首次打开需 Reload Maven 项目，构建与验证的入口见下文「开发流程」。

## 开发流程

1. **写代码前**：遵循 `AGENTS.md` 的 Superpowers 工作流（brainstorming → writing-plans → TDD → 代码审查 → 完成前验证）。组件新建或重大修改必须有设计文档 `docs/superpowers/specs/YYYY-MM-DD-<component>-design.md`（含颜色方案与对比度验证、动画、自检方案，并引用组件设计规范）。修改开发规范本身时，先在 `docs/decision-log.md` 记一条，再改规范正文。
2. **改动后先跑快检**（增量编译，只跑改动类自身的自检和文档、资源检查，秒级反馈）：

   ```
   python tools/quick-checks.py              # 默认检查未提交的变更
   run-tests.bat                            # JUnit 快速通道：test/java 下的 *Test 自动发现
   java -ea -cp out org.swelement.ui.AstXxx  # 单组件自检：每个组件都有 main → selfCheck
   ```

3. **提交前跑全量门禁**：`run-checks.bat` 全绿（跨平台等价入口 `python tools/run-checks.py`；编译、全部组件自检、文档一致性、示例代码漂移检查，项数以 run-checks.bat 清单为准，`tools/run-checks.py --discover` 防漏）。这是提交前的权威验证。**快检不覆盖引用方，不能代替全量**。
4. 复杂修改先写实施计划 `docs/superpowers/plans/YYYY-MM-DD-<feature>-plan.md`，按可独立验证、独立提交的任务拆分。

## 维护规则（2026-10-26 W0-3 立档）

本节是摘要，完整规则见开发规范 §7（生命周期与资源）和 §12（测试与自检规范）。

- **selfCheck 禁新增 `Thread.sleep`**：条件同步一律用 `framework.util.AwaitUtil.edtAwait(condition, timeoutMs, what)`——条件满足即返回、超时必抛 `AssertionError`（把「等不够的偶发挂」变成确定性失败）、EDT 内（SecondaryLoop 嵌套泵）外（裸轮询）两路径均不阻塞事件派发；存量 sleep 按「**触碰即改**」随批替换。JUnit 数据层用例见 `AwaitUtilTest`。
- **巨类「触碰即拆」**：单文件超 ~3000 行者（AstTableCore / AstChart / AstTable / AstSelect / AstIcon）逢触碰批次顺手抽出一个内聚类（渲染器 / 手势 / 导出协调等），纯内部重构、公共 API 零变化，像素级自检与视觉基线守护。

## 组件贡献检查清单

新增/修改组件必须满足以下约定，完整规范见 `docs/superpowers/specs/component-design-guidelines.md`，文档覆盖台账见 `docs/framework/api-checklist.md`。

### 四覆盖维度（公共 API 缺一不可）

- [ ] **检查**：新增检查写成 JUnit——`test/java/org/swelement/<包>/<类名>Test.java`，与被测类同包，用 `org.junit.Assert` 断言、不开窗口；`run-tests.bat` 与 `python tools/run-checks.py --junit` 自动发现，不用登记。存量组件的类内 `selfCheck()` 已冻结，只改已有断言。产品代码不得有运行期 `assert`（门禁 `RuntimeAssertCheck`），写法见开发规范 §12.1。
- [ ] **文档页** `docs/components/<name>.md`——自 B3 起新组件建库即带文档页（缺口只出不进）。
- [ ] **README 索引**：`README.md` 组件表加行。
- [ ] **Showcase**：`ComponentShowcase` 页内演示入口。

### 线程

- [ ] 切换主题、密度、语言放在 EDT 上，或在没有窗口显示时做；有窗口显示的后台调用会被投递到 EDT 并告警（规范 §6.2）。

### 日志

- [ ] **日志经 `AstLog`**：产品代码不直接写 `System.out` / `System.err`，也不调用不带参数的 `printStackTrace()`；每个类取一个 `private static final AstLog.Logger LOG = AstLog.get(本类.class);`（规范 §10，门禁 `LogDirectWriteCheck`）。

### 对比度（所有状态都要断言）

- [ ] 文字与背景对比度：启用状态下 ≥ 4.5:1（WCAG 2.1 AA），默认/hover/active/focus/loading/plain/text 及尺寸档组合全覆盖；禁用态 ≥ 3:1（2026-12-07 裁定，见开发规范 §3.2）。
- [ ] `selfCheck()` 必含所有状态的 `ElementTheme.assertContrast(fg, bg, where)` 断言。
- [ ] 禁止浅色背景配白色/浅色文字（plain 白字白底、disabled 浅灰字浅蓝底均不允许）；禁用墨一律 `theme().getTextDisabled()`。

### Token 纪律

- [ ] 颜色一律 `theme().getXxx()` 实例令牌（明暗自动切换），禁止硬编码色值；`ElementTheme.PRIMARY`/`FONT` 等静态常量已删除，引用即编译失败。
- [ ] 间距走语义层 token（`getSpaceInline/Element/Group/Section`）或 `Space` 枚举，禁止 13、7、42 等栅格外字面量；同一组件禁止不对称 padding。
- [ ] 尺寸档位一律 `SizeTier` 枚举 + `Theme.getControlHeight(SizeTier)`；文字一律取四个排版预设（`getFontTitle/Subtitle/Body/Caption`），禁止手动组合字号与字重。

### 阴影

新组件**禁止自绘阴影**：弹层类经 `AnimatedPopup`（自动获得 `PopupShadow` 预烘焙阴影），容器卡片类复用 `AstCard` 的 `Shadow` 枚举。改任何阴影参数都会改渲染像素，必须走视觉轮评审。

### 动画与文案

- 动画一律 `Animator` + `AnimationClock` 共享时钟，时长取 `Theme` 动效 token（fast/base/slow 三档）；禁止私建 `javax.swing.Timer`、`Thread.sleep`；状态动画必须可中断续接。
- **用户可见文案一律 `AstMessages` key 化**（2026-09-27 起，中文直写豁免已废止）；selfCheck 断言文案、异常消息、demo 数据不在此列。
- **周期任务必须自熄或可见性门控**（perf-idle，2026-09-29）：新增任何 `javax.swing.Timer` 循环或 `Animator.goLoop` 常驻动画，必须二选一——① **自熄**：到达目标/宿主隐藏时自停（范本：`AstChart.tipMoveTimer`——位移 `|dx|≤1` 到达即 `stop()`，`!tipLayer.isShowing()` 也 `stop()`）；② **可见性门控**：`AnimationManager.register` 创建的动画已统一按宿主 showing 门控（隐藏卡页/最小化窗口不驱动），独立 Swing Timer 照 `AstCarousel` autoplay 挂 `HierarchyListener`（隐藏停表、重显按语义位重臂）。每个新 Timer/goLoop 的 selfCheck 必须附**停点断言**（隐藏或结束后 `isRunning()==false`/定时器停转/重显恢复三态），否则组件在隐藏页常驻空转、空闲 CPU 永不回收。

## i18n 约定

详见[国际化](docs/framework/i18n.md)与 `src/org/swelement/framework/util/AstMessages.java` 类注释。

- **用户可见文案零裸键**：一律经 `AstMessages.get/getFmt` 取值，资源齐全时界面不得出现键名字符串。资源包整个缺失是打包或部署的错误：界面会显示键名，并每个进程打一条 `error` 说明原因，不替它兜底。
- **两处同步**：`messages.properties`（中文）和 `messages_en.properties`——键/值改动两处一起改（2026-12-08 起；此前另有 `messages_zh_CN.properties` 和代码内的 `DEFAULTS` 表）。两包键集相等由 `AstMessages` 的自检断言，见开发规范 §11。
- **键命名**：全小写、多词段连字符，`组件前缀.用途段`（如 `messagebox.button.ok`、`form.validation.date-range`）；参数化文案用 `{0}`/`{1}` 占位。
- **字面量键必须有定义**：直接写在 `AstMessages.get("…")` 实参上的键要存在于 `messages.properties`（门禁 `I18nKeyCheck`）；缺键时返回键名并告警一次，自检里出现告警即门禁失败。
- **en 非空门禁**：`messages_en.properties` 全键非空由 completeness 自检把关（白名单仅 `pagination.page`）；新增语言包照抄基础包键位翻译值，properties 一律 UTF-8 无 BOM。

## 文档要求

- 示例代码会被 `DocSnippetCheck` 真编译：README 与 `docs/components/` 下的 ```java 语句型代码块合成包装类对照 `out/` 编译（签名漂移即失败）；`docs/framework/` 下片段做 `org.swelement.*` FQCN 存在性校验。**先写代码后写文档，以编译兜底**。
- 文档中的 `java -cp out <类>` 命令与 markdown 相对链接均要求真实存在。
- 组件文档页参照既有页面结构（快速开始/用法/方法表），新组件页随代码同批交付。

## 发布

发布用一条命令（开发规范 §14.1），细节见 `docs/decision-log.md` 的 D27：

```
python tools/release.py <版本号>            # 改版本号 + 打包 + 签名 + 出 bundle
python tools/release.py build --skip-sign  # 只演练，不签名
python tools/release.py verify <版本号>    # 上传并 Publish 之后核对
```

发布前先把全部改动提交掉：`bump` 要求工作树干净。签名需要环境变量 `CENTRAL_GPG_PASSPHRASE`；gpg 依次从环境变量 `GPG`、PATH、Git for Windows 自带的 `usr/bin` 里找，所以 PowerShell 和 cmd 里也能直接用 Git 自带的 gpg。`build` 在清空 `dist/` 之前、带版本号的用法在改版本号之前，先检查 gpg、私钥、口令这三项，缺哪一项都以退出码 2 退出、什么都不动；可以单独跑 `python tools/make-central-bundle.py --check-signing` 预先确认。`package` 会先清空 `dist/` 再重建，旧的发布产物要留着的话先备份。上传到 Central Portal 和点 Publish 是手工步骤；之后打 tag，用 `verify` 核对，再把 `pom.xml` 的 `api.diff.baseline` 改成刚发布的版本，跑一遍门禁后提交。门禁里的 `VersionCheck` 保证 pom、README、CHANGELOG 的版本号和 scm tag 一致；改版本号只用 `release.py bump`。

## 提交规范

`<type>(<scope>): 中文描述`；type 取 `feat` / `fix` / `refactor` / `docs` / `chore`，scope 为模块或组件名。一次提交一个完整、可验证的改动（自检先行，验证证据随提交说明）：

```
feat(table): 客户端内建分页——模型层切片（筛选→排序→分页）+ 门面转发
fix(form): 取值静默失败显式化——registerValueExtractor 注册表 + 未知类型抛 IAE
refactor(theme): pickTextColorForBg 策略统一——基类委托 ElementTheme 三候选单源
docs(framework): 入门指南增补从原生 Swing 迁移章节
```
