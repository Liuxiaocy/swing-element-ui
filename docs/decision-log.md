# 决策日志（Decision Log）

> 用途：批次执行中的**方向性决策**集中记录，供评审——方向不对的条目在此标记驳回，
> 后续批次即时纠偏。与 CHANGELOG（版本账）/ progress.md（过程账）分工不同，本文件只记
> 「为什么这么做」与「备选是什么」。格式：编号 / 决策 / 理由与证据 / 备选项 / 待用户确认。

---

## W0+W1-1 批次（2026-10-26）

### D1 · CI 矩阵分层：JDK 8 全量、11/17/21 只跑「编译 + JUnit」【方向确认】

- **决策**：ci.yml 改 include 矩阵——JDK 8 × (windows, macOS) 跑全量 `--all`；JDK 11/17/21 × windows 只跑
  编译 + `--junit`（数据层）。**不放**全量像素门禁到新 JDK。
- **理由**：像素级自检按 JDK 8 字体栅格校准；新 JDK freetype 版本差异会带来环境性像素漂移，与产品缺陷
  不可区分，盲放全量会让 CI 长红。
- **证据**：本地已实证 JDK 26（比 CI 矩阵更新的版本）全量编译零错误 + AwaitUtilTest 5 例 + 三个新自检
  （AstMessages / AwaitUtil / **AstPopconfirm 含真窗弹层**）全绿——「编译 + JUnit」层在新 JDK 上是安全承诺。
- **备选**：全部 JDK 跑全量（首跑大概率红，且红因多为环境漂移而非缺陷）。
- **后续放宽条件**：新 JDK 的 junit job 首个绿跑后，可试验性把某个新 JDK 升为全量并观察一周。
- **备注**：README 尚未加「已在 8/11/17/21 验证」字样——**等 CI 首跑绿了再加**，避免未验证声明。

### D2 · Popconfirm 基于 AnimatedPopup 直建（非组合 AstPopover）

- **决策**：新组件直接持 AnimatedPopup，复刻 AstPopover 的机制范式（懒注册 / wrap 触发件 / toggle /
  外部点击关闭），但自建无标题栏的紧凑 ConfirmCard。
- **理由**：AstPopover 的卡片结构固定为「36px 标题栏 + 分隔线 + body」，Element Popconfirm 形态是
  「图标 + 文案 + 按钮行」；组合 Popover 会带出不想要的标题栏，直建的增量代码很少（机制照抄范式）。
- **备选**：`new AstPopover(msg, buttonRow, dir)` 组合——标题栏去不掉，形态不符，弃。

### D3 · 确认钮默认 PRIMARY（非 DANGER）、默认方位 ABOVE

- **决策**：确认钮类型默认 `PRIMARY`，删除等危险场景由业务侧 `setConfirmType(DANGER)`（demo 两态都展示）；
  弹出方位默认 `ABOVE`。
- **理由**：对齐 Element/AntD 默认（默认 primary / top）；库不应替业务预设危险语义。

### D4 · 确认回调「先关弹层再回调」；Esc/外部点击不触发任何回调

- **决策**：`confirmClicked()` 先 `hidePopconfirm()` 再 `run()` 回调；dismiss 通道（Esc/外部点击/触发件再点）
  只关闭，零回调。
- **理由**：回调里常见「弹 AstMessage 成功提示 / 打开下一个 Dialog」，弹层若还在关闭链上会与后续弹窗冲突；
  「外部点击≠确认」是 Popconfirm 的存在意义（selfCheck 断言计数守卫 + 反向验证 REV-B 实证）。

### D5 · i18n 三组件键 + 十 demo 键四源机械落盘

- **决策**：`popconfirm.default-trigger/confirm/cancel` 三键 + demo 页 10 键，Python 脚本按排序锚点插入
  四源（3 properties + DEFAULTS），CRLF 保真，未走 DumpDefaults 重生成（避免重写 275KB 文件引入风险）。
- **理由**：DEFAULTS 手抄禁令的本意是防值漂移，本次由 AstMessages.selfCheck 的 DEFAULTS⇄基础包双向断言
  闸把关（实测绿）；全量 dump 重生成留待下一个大批次顺手做。
- **备选**：跑 dump 脚本全量重生成——一次重写整个 DEFAULTS 区，diff 噪声大，本批不值。

### D6 · AwaitUtil 双路径设计（非 EDT 裸轮询 / EDT SecondaryLoop 嵌套泵）

- **决策**：`edtAwait(condition, timeoutMs, what)` 按调用线程自动分流；JUnit 层只测非 EDT 纯逻辑路径
  （保持「无 EDT 无窗口」runner 哲学），EDT 路径由 selfCheck（run-checks 层）验证。
- **理由**：selfCheck 主线程等待时 EDT 本就空闲（现 sleep 模式工作的原因），裸轮询足够且零 AWT 依赖；
  EDT 内等待必须泵事件（SecondaryLoop），两条路径各有其正确性边界。
- **规则落地**：CONTRIBUTING 新增「维护规则」节——selfCheck 禁新增 Thread.sleep（触碰即改）、
  巨类触碰即拆；存量约 200 处 sleep 不做一次性大迁移（避免大面积回归风险），按批替换。

### D7 · 门禁计数：run-checks.bat 193 → 195（+AstPopconfirm +AwaitUtil）

- 中途踩坑记录：重编号时一度把分母写成 197（193+2 误算为 197），label 计数复核抓出后当场修正为 195。
  三只 bat（build/run-checks/run-tests）全部经 Python CRLF 保真写入（项目 2026-10-05 LF 事故既定纪律）。

### D8 · 合成鼠标事件口径（自检基础设施沉淀）

- 8 参 MouseEvent 构造器 `getButton()=NOBUTTON`，经 LightweightDispatcher 派发时
  `getMaskForButton(0)` 直接抛 IAE——**必须用 9 参构造器显式传 `BUTTON1` 并带
  `BUTTON1_DOWN_MASK` modifiers**。已在 AstPopconfirm.selfCheck 注释留档（与既有 postEvent 回退口径同页可查）。

---

## 待用户决策（阻塞项）

### U1 · Maven Central 命名空间策略（W0-2，阻塞 Q1 发布）

三选一，**需要你拍板**（涉及账号/域名归属，我无法代办）：
1. **`io.github.<你的GitHub用户名>`**（推荐）：零成本，用 GitHub 账号在 Central Portal 验证即得；
   缺点是坐标变更（当前 pom 是 `org.swelement`），1.6.0 前定下最合适；
2. **保留 `org.swelement` + 购买 swelement 域名**：坐标不变，但要域名年费 + DNS 验证配置；
3. **GitHub Packages 先行**（`com.github.<user>` 私仓坐标）：无审核最快，但消费方要配 PAT，
   不适合对外开源分发（适合同步双发）。
配套准备（已就绪，不阻塞）：pom 的 sources/javadoc jar、Apache-2.0、scm、tag 习惯均满足 Central 要求，
只差 gpg 密钥与发布 profile（决定命名空间后 10 分钟接入）。

### U1 · Maven Central 命名空间策略（W0-2）——✅ 已闭环（2026-10-26 用户名到位）

用户裁定：`io.github.<GitHub用户名>`；GitHub 用户名 = **Liuxiaocy**（用户口述；本环境 TLS 拦截无法
在线核验 profile，Sonatype 侧注册时自会验证）。已落地：pom groupId → **io.github.Liuxiaocy**（Java 包名
org.swelement.* 与 Automatic-Module-Name 维持不变——包名≠坐标、模块名稳定）；central profile 注释更新。
scm 维持指真实 Gitee 源（不预填尚未建立的 GitHub 镜像仓库，避免再造 404 占位——D10 教训）。
**剩余为用户侧动作**：① Central Portal 注册（Liuxiaocy 账号登录，验证 io.github 命名空间——按提示在
账号下建验证仓库/文件即可）；② gpg 密钥生成并发布公钥；③ settings.xml 配 central server token；
④ `mvn -Pcentral deploy` 首发。若 Sonatype 校验对小写有要求（GitHub 用户名匹配应为大小写不敏感，
若有例外），groupId 一行翻转为全小写即可。

### U2 · 1.6.0 发版切分 ——已裁定：现在就发

未发布区（高级交互两期 + W0/W1-1 批）直接发 1.6.0；Backtop 挪入下一批（与 W1-2 DatePicker 快捷面板
同批）。scm 404 占位顺手修正为 Gitee 真实源（D10：发布 pom 的元数据不应指向不存在的仓库）。

### D9 · 发布 profile 先备但不激活

central profile 含 gpg 3.2.4 + central-publishing 0.6.0，惰性设计（不 -Pcentral 零影响）；
版本插件号按 Central Portal 当前主流口径，首次真实发布时如有版本漂移以 Portal 文档为准。

### D10 · scm 指向修正

原 scm 三行指 github.com/swelement/swing-element-ui（404，1.0.0 起的占位）——发布 pom 元数据指向
不存在的仓库属缺陷，改指真实 origin（gitee.com/liux1224/swing-element-ui）；GitHub 镜像建立后随
U1 命名空间一并切回。

### D11 · W1 批次二决策（2026-10-26）

| 决策 | 方向 | 被弃备选（原因） |
|---|---|---|
| 快捷项求值时机 | **点击时求值**（Supplier 延迟到点击） | 构造时快照（「近 7 天」会随时间漂移过期） |
| 快捷项视觉 | 自绘文字项 + hover=todayInk（AA 派生） | AstButton plain/link（chip 形态与 Element 快捷列文字形态不符）；裸 primary hover（2.78:1 违 AA） |
| 快捷项点击后 | 选值 + fire 监听 + **关闭弹层** | 保持打开（Element Plus 同款即关闭；少一步操作） |
| 单值模式快捷 | V1 静默忽略（不报错） | 同步支持（单值快捷价值低，摊薄测试面） |
| Backtop 形态 | extends AstFloatButton + bind 状态机 | 独立组件（重复 40px 圆底/hover/语义名全套）；组合持有（is-a 关系成立，继承更省） |
| Backtop 定位 | 宿主 JLayeredPane 承担（FloatButton 哲学） | 组件自动挂 layered pane（隐式魔法，A1 dispose 前生命周期难管） |
| 回顶动画 | 一次性 core.Animator（完成自释放） | AnimationManager 常驻通道（一次性副作用动画不入通道体系，perf-idle 口径） |
| groupId 大小写 | `io.github.Liuxiaocy`（用户名原样） | 全小写（Sonatype 对 GitHub 用户名匹配应大小写不敏感；若校验从严，一行翻转） |

### D12 · A1 生命周期批次决策（2026-10-26，spec 2026-10-26-dispose-lifecycle）

| 决策 | 方向 | 被弃备选（原因） |
|---|---|---|
| 泄漏根治 | 广播注册表**弱引用化**（防呆兜底） | 仅显式注销（忘调即泄漏——现状病灶本体） |
| dispose 语义 | 资源收口 + 终态（addNotify 拦截重挂），**不抛** use-after-dispose | 每方法 ISE（侵入 111 个子类，Swing 生态无此惯例） |
| dispose 结构 | final 模板 + protected onDispose 钩 | 可覆写 dispose（子类漏 super 即破坏注销不变量） |
| CrudPage 取消时机 | **removeNotify 不取消**，终局取消归 dispose | removeNotify 即取消（瞬态出树可能是暂时的——JTabbedPane 切页/重挂先例，会丢「切页回来已刷新」行为；瞬态串台由世代号守卫兜底）——此为 spec 初稿的实施期修订 |
| cancel 口径 | cancel(false) 不打断业务线程 | cancel(true)（load 可能持 JDBC/IO 中间态，中断语义属业务层） |
| WeakListenerList 位置 | core 包（framework→core 依赖方向成立），无独立门禁条目 | framework/util（AstMessages 所在；但 core 不依赖 framework，方向反了） |
| GC 探针 | 独立方法内注册（帧弹出即无强引用）+ ≤50×(gc+10ms) 循环 | 内联 new（栈槽驻留风险致探针自身 flaky） |

### D13 · AnimatedPopup 关窗级联缺陷（立案未修，2026-10-26 实证）

**现象**：任一弹层（Select/DatePicker 等下拉）处于打开态时直接 dispose 宿主窗口 → 层级/移动监听在 AWT removeNotify 级联中同步 `parent.remove(popup)`，打断 children 迭代 → `Container.removeNotify` 抛 `IndexOutOfBounds: Index 1, Size 1`（最小复现：open popup → close frame；本批 Select 远程自检稳定触发）。**既有潜伏缺陷，非本批引入。**
**修复试验与回退**：dismissForContextChange 整段推迟一拍（invokeLater）可消除崩溃，但挂住 AnimatedPopup 992 行自检（多处依赖同步关闭时序）——修复需连同其自检确定性化，专项批次实施。
**临时规避**：关窗前先收弹层（ESC / 选中收起）。
**REV 取证教训**：断言级取证两次被 finally 内的 D13 崩溃掩盖（Java 异常替换语义）——REV 场景的收尾动作必须与断言路径解耦。

### D14 · F1 批次决策（2026-10-26）

| 决策 | 方向 |
|---|---|
| 远程结果不客户端二次过滤 | 服务端模糊口径优先 |
| provider 异常静默空结果 + err 留痕 | 键入场景不弹通知 |
| allowCreate 判定 | label 严格 equals；创建行 = CreateOption 子类物化走既有 choose |
| dispose 断言口径 | 字段级确定性（停表/清句柄）；回填不落的端到端 REV 由 CrudPage REV-A1 同范式背书（本件中和实验三次行为剧变，单行取证受 D13 噪声干扰） |

### D15 · F2 懒装载决策（2026-10-26）

| 决策 | 方向 | 被弃备选（原因） |
|---|---|---|
| 装载触发点 | 全部汇聚 expandNode（点击/双击/键盘 → 一处挂懒路径） | 各入口分别拦截（易漏键路） |
| 装载中视觉 | V1 无占位 spinner 行（展开态箭头即「装载中」信号，秒级完成） | 临时占位子节点（污染模型/选中逻辑）——行级 loading 留 V2 |
| 空/null 结果 | 落叶收箭头（Element load 空数据同语义） | 报错行（业务侧自行在 loader 内提示更合适） |
| 终局守卫 | isDisposed 置于回调头（loadingNodes 先除名——树弃用后标记存留无害） | 先清标记再守卫（弃用树上多一次无意义写） |
| REV 手法 | 回调引用直持 + dispose 后手动投放（确定性） | e2e 线程竞态取证（F1 批 D13 噪声教训） |

### D13 · AnimatedPopup 关窗级联缺陷 —— ✅ 已修复（2026-10-26 专项批）

原立案内容见上（弹层开着关窗 → dispose 级联同步摘除打断 AWT 迭代）。**修复方案**：`insideAwtTeardown()` 栈判别器（java.awt/javax.swing 的 removeNotify 帧在栈上 = 拆除级联）→ `hidePopupOnTeardown()` 静默收尾（无树变更、无 dismissListener 副作用）。**被弃方案**：① isDisplayable 判别（级联期间窗口仍 displayable，实测无效）；② dismissForContextChange 整体推迟一拍（消崩溃但挂 992 行自检的同步关闭时序）。运行期行为逐字不变——判别器只在崩溃那一帧改变路径。REV-D13：中和判别器 → IOOBE 精确复现。

### D16 · N2 决策（2026-10-26）

| 决策 | 方向 | 被弃备选（原因） |
|---|---|---|
| 刷新落点 | AstCrudPage（消费方），DataLoader 接口不动 | DataLoader 加调度（业务接口混入 UI 生命周期职责） |
| 刷新门控 | 到期时 isShowing 检查（跳过本轮） | removeNotify 停表/addNotify 重臂（瞬态出树语义，D12 先例） |
| 闪示差异口径 | 同长度 + Arrays 逐列 equals | 行键比对（业务键未知）；增删行闪新行（V1 边界不闪） |
| 闪示墨色 AA | 闪示混入行底、墨色走既有实效底派生链 | 单独闪示墨色（两套 AA 口径易漂） |
| 闪示时长 | 新 Theme default token 2000ms | 复用 animSlow（300ms 太短不可感知） |

### D17 · W3-1 品牌主题决策（2026-10-26）

| 决策 | 方向 | 被弃备选（原因） |
|---|---|---|
| 实现形态 | 双基座子类（Light extends ElementLightTheme / Dark extends ElementDarkTheme） | 薄委托包装类（Theme 抽象方法全量手写 60+ 委托样板）；反射 Proxy（default 方法需 MethodHandles 黑魔法） |
| dark 派生重算 | 显式覆写三派生位 | 依赖接口默认虚调用（基座 static final 字段覆写会短路——实现期实测发现） |
| AA 保障 | 派生即合规（ensureContrast 链构造保证） | build 时逐对断言（无"坏 primary"硬失败场景——所有消费点自适应） |
| 序列化格式 | properties 三键 | JSON（零依赖承诺需引库/手写解析器） |
| build 副作用 | 即注册（同名热替换） | 纯构建（两步式易漏注册；同名 put 语义天然幂等） |

### D18 · W3-2 密度档决策（2026-10-26）

| 决策 | 方向 | 被弃备选（原因） |
|---|---|---|
| 挂接点 | getControlHeight 唯一来源内联密度（ThemeManager.getDensity 静态读） | Theme 增密度字段（值对象混入运行态）；包装主题（与 BrandTheme 叠加组合爆炸） |
| 梯表 | 三档独立梯（34/28/24 · 40/32/28 · 46/38/32），DEFAULT 零漂移 | 等比缩放（SMALL 档比例失真；零漂移无从保证） |
| 切换广播 | 复用 fireThemeChanged(cur,cur) | 独立 DensityListener 体系（组件侧第二套监听接线成本高；默认钩 revalidate 即所需） |
| 字号 | 不随密度（V1 边界） | 联动（排版预设独立体系，联动波及全部手排文字位） |

### D19 · W3-3b Cascader 键盘决策（2026-10-26）

| 决策 | 方向 | 被弃备选（原因） |
|---|---|---|
| 动作路径 | 全键位汇聚 onColumnClick（展开/选定/勾选复用点击路径——回调语义零分叉） | 键盘独立选择通道（两套语义漂移面） |
| → 与 Enter | 同一 expandKbd（有子展开、叶选定，Element 同款） | → 只展开不选（Enter 补选——两键位语义重叠） |
| ← 回级 | 纯游标回位（不动 selectedPath——回看不是撤销） | 逐级撤销 selectedPath（与点击语义冲突） |
| 激活环内缩 | 4px 内缩 1.5px 描边 | 贴边 2px（踩中既有「行缘墨迹」像素探针——首测即中，内缩后过） |

### D20 · W4-1 命令面板决策（2026-10-26）

| 决策 | 方向 | 被弃备选（原因） |
|---|---|---|
| 执行时序 | 先收起再执行（Popconfirm D4 同律——回调弹窗/导航不与关闭链冲突） | 先执行后收 |
| 匹配排序 | title 命中排前、keywords 命中次之（注册序内稳定） | 相关度打分（V1 数据量小无必要，后续可加 MRU） |
| 热键承载 | 零尺寸组件 + WHEN_IN_FOCUSED_WINDOW（挂窗口树即全局） | Toolkit 全局键（跨窗口劫持，demo/多窗场景误触） |
| 行交互 | 键盘优先 + 点击执行（无 hover 动画） | 复用 CascaderRow 全套（hover 动画对面板场景收益低、代码面大） |

### D21 · W4-2 LLM 契约层决策（2026-10-26）

| 决策 | 方向 | 被弃备选（原因） |
|---|---|---|
| JSON 解析 | 手写 MiniJson（~300 行 + 行:列 定位） | 引第三方库（违背零依赖）；properties/简化格式（LLM 生态即 JSON） |
| validate 语义 | 返回错误列表不抛出（回喂模型自纠闭环） | 抛异常（调用方拼消息，回喂链路断裂） |
| 宽严带 | type 大小写不敏感 + RADIO 归一 SELECT；未知键严格报错 | 全宽容（结构漂移无防线）/ 全严格（模型小偏差即废） |
| 数值层 | Double 统一（表单值字符串化消费） | BigDecimal（表单场景无此精度需求） |
| Demo 回路 | 离线贴 JSON 即时渲染（= 接真模型后的同一回路） | 调真 API（网络依赖、不可门禁化） |

### D22 · W4-4 图表增强决策（2026-10-26）

| 决策 | 方向 |
|---|---|
| 瀑布 run 累计 | 全量计算（窗口只影响绘制范围——截断 run 会破坏累计语义） |
| 箱线 zoom | 类目窗口化（五数/异常点随类目走，无跨类目状态） |
| K 线缩略 | 影线 1px + 实体 max(1, candleW-1)px 段（band 窄时退化为线，>3px 烛宽封顶） |
| crosshair 下沉 | 本批未做（基类 hover 面需重构，独立批次评估） |

### D24 · W3-4 HiDPI 实测（2026-10-27 用户实测通过）✅

125%/150% 非整数缩放下全量门禁通过、动画脏矩形残影与 1px 线条发虚两项症状均未出现——条件防护不需实施（备案关闭）。README 已知限制改口"已验证通过"。

### D25 · Maven Central 首发（2026-10-28）✅

**坐标**：`io.github.Liuxiaocy:swing-element-ui:1.9.1` 公网可拉。
**首发教训**（后续版本部署参考）：
1. Windows GnuPG 2.4.9 需配 `~/.gnupg/gpg.conf: pinentry-mode loopback` + `~/.gnupg/gpg-agent.conf: allow-loopback-pinentry` + `gpgconf --kill gpg-agent` 重启——否则 pinentry 弹窗阻塞命令行；
2. maven-gpg-plugin 3.2.4 在 Windows 上与 GnuPG 2.4.x 有兼容问题（Exit code 2 持续，即使 loopback 已配）——**手动签名是可靠回退**：`gpg --detach-sign --armor --pinentry-mode loopback --passphrase <pwd>` + Python zipfile 打正确路径；
3. central-publishing-maven-plugin 0.6.0 的 `.locks` 目录被打入 bundle 导致 Central 校验拒绝——0.12.0 可能已修，但手动路径更可靠；
4. bundle 路径必须**不含前缀目录**——`io/github/...` 直起，不能有 `manual-deploy/io/...`。

### D26 · Central 命名空间验证失败诊断（2026-11-02）🔍 进行中

**诊断结论**（用户 portal 查证）：10-28 的 1.9.1 bundle 校验失败根因 = **`Namespace 'io.github.Liuxiaocy' is not allowed`**——portal 账号未验证该命名空间。`io.github.<用户名>` 命名空间绑定 GitHub 身份：须以该 GitHub 账号 SSO 登录 portal（或 Account → Linked Accounts 关联），再在 Namespaces 页 Add + Verify；GitHub 用户名**大小写须与规范形式完全一致**（pom groupId 亦须随之）。

**修复路径**：①portal 关联 GitHub 账号 Liuxiaocy → ②Namespaces 验证 `io.github.Liuxiaocy`（若 GitHub 规范大小写不同则 pom/README/CHANGELOG 坐标同步改）→ ③`package-jar.bat` + `tools/make-central-bundle.py`（口令走 `CENTRAL_GPG_PASSPHRASE` 环境变量）出 1.11.0 签名 bundle → ④上传 → **显式点 Publish** → ⑤curl repo1 验证 200。

**同批就绪物**：`tools/make-central-bundle.py`（D25 手动路径固化：直根结构/无 .locks/校验和/--skip-sign 本地验证模式；1.10.0 已本地验证 12 件结构）。A1 首发口令 `--passphrase-fd 0` + `--batch` 加固项约定在首次真实签名时一并验证后固化。

**D26 补记（同日）**：用户以 GitHub SSO（Liuxiaocy）登录 portal，Namespaces 页显示已授权命名空间为 **io.github.liuxiaocy（全小写）**——portal 将 GitHub 用户名规范为小写后授权。裁定：pom groupId 及全部坐标引用改小写（1.11.0 发布前修正，无已发布版本需迁移）；make-central-bundle.py 的 GROUP_PATH 硬编码改为 pom groupId 运行时派生（同类漂移一次性根除）。

### D26 终局 · Maven Central 上线成功（2026-11-02）✅

**坐标**：`io.github.liuxiaocy:swing-element-ui:1.11.0`——repo1 metadata 200（latest/release=1.11.0）、jar 3,912,158 字节、SHA1 与本地逐位一致（8fbf320e…）。
**发布链路**（全要素对齐后才过）：命名空间 Verified（portal 将 GitHub 用户名规范全小写）→ pom groupId 小写 → bundle 三段 Maven 布局（groupId/artifactId/version——首次上传丢 artifactId 段被拒）→ GPG loopback 签名（重跑须 --batch --yes，否则 Overwrite? 询问无 tty 挂）→ 公钥在 keyserver.ubuntu.com → 上传 → VALIDATED → **显式点 Publish**（10-28 失败链的最后一环）→ repo1 同步约 10 分钟。
**教训增补**：①portal 错误消息「File path X is not valid for file Y」= 路径与 pom 坐标不一致，对着 pom 三段逐字核；②bundle 构建器 GROUP_PATH/前缀一律从 pom 派生，永不再手写路径。

### D27 · 开发规范结构性修订（2026-12-07）✅

**背景**：从「要用这个框架开发软件项目」的开发者视角评审整个项目后，用户要求先设计规范、再开始整改。评审发现规范缺了六块规则（线程、生命周期、无障碍语义、日志、兼容性与废弃、发布与 CI），有五处与代码不一致，并混入了历史叙述和待办。评审证据与整改路线见 `docs/superpowers/specs/2026-12-07-standards-revision-and-remediation-design.md`。

**裁定**：

1. **组件级监听器改为强引用**，取代 2026-11-08 A5「监听器注册规范」的弱引用多播规则。弱引用只保留给 `ThemeManager`、`AstMessages` 两个进程级注册表。A5 原裁定当时只记在 CHANGELOG 和 A5 设计文档里，没有进本日志，在此补记。整改在批次一。
2. **禁用态的文字和图标对比度统一为对底 ≥ 3:1**。此前规范要求禁用态也达 4.5:1，实际有三种做法并存。整改在批次二，实施前先出前后对比图给用户确认。
3. **质量优先级五级**：正确性与线程安全，可访问性，内容完整，视觉一致，性能。
4. **发布固化手工路径为一条命令**，不迁 Maven deploy。
5. **存量自检迁移分期**：先做第 0 期，全量迁移等试点量出成本再定。

**规范本身的改动**：

- `component-design-guidelines.md` 定位为唯一现行开发规范，重新组织为 16 章，新规则带「生效」或「迁移中」标注。`docs/superpowers/` 下的其余文件是历史稿。
- 以下内容从规范移入本条，它们是待办或历史，不是规则。

**移入的延期事项**：

- **HiDPI**：非整数缩放下 1px 线条发虚的防护（按物理像素画），出现对应症状时再实施。动画残影一项已由 `AnimationManager` 的整绘回退落地，另见 D24。
- **行高 token**：多行文本需要可控行距的首个组件出现时，再给 `Theme` 加 `getLineHeight()`。多行文本目前由 JTextArea 的默认行距承载。
- **色板阶梯**：success、warning、info 的浅色和深色变体，按 `getDangerText()` 的做法在首个消费组件出现时增补，不预铺全色板。
- **阴影三档**：sm（卡片常态）和 md（悬停）的透明度已入 `Theme.getShadowAlphaSm()`、`Theme.getShadowAlphaMd()`；lg（弹层）的参数在 `PopupShadow` 的预烘焙里，不经 Theme 令牌。三档参数的统一迁移留待视觉评审。
- **`setHighlightOnHover` 更名**：语义上应叫 `setHoverHighlightEnabled`，因为改名成本高于收益而保留原名，留待下个主版本。
- **分层存量例外**（不得再增加）：`framework` 引用 `ui` 的 `BenchRunner`、`MemoryProbe`、`UiLargeBench`、`AstBindings`（引用 `FormValueProvider` 接口）；已废弃的薄别名 `ui.AstListPage` 继承 `composite.AstListPage`。
- **`pickTextColorForBg` 统一**（2026-09-28）：基类与各组件委托 `ElementTheme.pickTextColorForBg`，统一前后经全色域、双主题扫描证明渲染逐位等价。规则本身保留在规范 §3.3。

**D27 裁定 1 的落地记录（2026-12-07）**：新增 `org.swelement.core.ListenerList`（强引用，方法集与 `WeakListenerList` 相同），65 处组件级注册点（49 个文件）迁移过去，广播代码不动；`WeakListenerList` 只剩 `ThemeManager`、`AstMessages` 两处。依赖「GC 后不再回调」的自检（`AstInputNumber`、`AstCarousel`、`AstChart`）反转为「GC 后仍然回调」，前置用 `SelfCheckBase.forceGc()` 证明 GC 确已发生。连带删除 `AstFilterBar` 里为绕开弱引用而设的强持字段，以及演示页里的同类写法。`AstPagination` 的分页监听也迁到 `ListenerList`，它的 `addPageChangeListener(null)` 由「翻页时才抛 NullPointerException」改为注册时抛 `IllegalArgumentException`。

三点补充裁定：

1. **存量注册口的 null 口径不变。** 各口现在并不统一：`AstTable` 的行点击口是 `add(null)` 抛 `IllegalArgumentException`，`AstUpload`、`AstForm` 等的 javadoc 写的是「null 忽略」，自检也有钉。这次只换容器，不改任何口的入参行为，所以 `ListenerList.add(null)` 忽略 null。§8.1 的「`add(null)` 抛 IAE」只约束新增注册口。存量广播循环里已有的逐监听器异常隔离（`AstForm.fireFieldChange`、`AstPagination.firePageSizeChange`、`AstWizard` 的步骤变更广播）同样不动，它与 §8.1「不逐个捕获」的差异登记为存量，改到那段代码时再统一。
2. **`AstForm` 摘除字段时注销适配器。** `AstForm` 的输入组件是调用方传入的，字段摘除后调用方往往还持有它。弱引用时适配器靠 GC 清出，改强引用后会一直挂着，已摘除的字段继续触发值变更回调。所以字段行改为登记注销动作，`removeField`、`clearFields` 时执行，由 `AstFormFieldChangeTest` 钉住。

3. **自制弱引用回调表遵守同一条。** `HoverRelay`（叶子悬停接力）的登记表对宿主回调也只留弱引用，而 `AstInput` 等七个组件把匿名回调直接传入，没有任何强引用：运行中一次垃圾回收之后悬停接力静默停摆，与本次要消除的缺陷同类。自检构造完立即派发、中间没有垃圾回收，所以一直没暴露；最终审查发现后当即修复。回调的强引用由宿主持有（`HoverRelay.track` 挂到宿主的 client property 上，`untrack` 撤下），登记表保持全弱引用——回调通常捕获宿主，登记表强持回调就等于钉住宿主。规范 §8.2 据此补了一句。复审时发现这一修法带来的回归：`AstRichTooltipManager.register` 对同一组件重复注册是覆盖语义，旧回调此前靠垃圾回收清走，改由宿主持有后就摘不掉了，注销之后仍被驱动。已改为覆盖之前先摘旧回调，由 `AstRichTooltipManagerTest` 钉住。规范 §8.2 据此再补一句：回调被持有之后不会自行消失，覆盖注册或注销时要显式摘掉。
**D27 裁定 4 的落地记录（2026-12-07）**：发布固化为 `python tools/release.py <版本号>`，打包逻辑从 `package-jar.bat` 移入 `release.py`（bat 变成薄包装），出 bundle 仍用 `tools/make-central-bundle.py`。顺带修掉一个发布缺陷：此前打包只拷 `messages*.properties`，`PinyinTable` 运行期要读的 `pinyin.txt` 没进 jar，已发布的 1.11.0 因此拼音匹配静默失效；新的打包拷全部资源文件，并在验收里断言。JDK 8 的探测统一为 JAVA8_HOME → JAVA8 → JAVA_HOME（须为 1.8）→ Program Files 与 Program Files (x86) 下的 `Java\jdk1.8*` → PATH，bat 和 Python 各有一个实现点（`tools/jdk8.bat`、`run-checks.py` 的 `find_java`），`UiVerifyTool.defaultJava()` 用同一条链，不再写死带版本号的绝对路径。

执行中发现并一并处理的三件事：

1. **`api-diff` profile 此前从未执行过对比。** `pom.xml` 里的 japicmp 插件只有配置、没有绑定执行阶段，对比的新版本又指向编译阶段还不存在的 jar，基线写死在一个从未发布的版本上。现在对比绑定到 `compile` 阶段：profile 里先把主 jar 打出来供对比读取，基线取 `api.diff.baseline`（当前是 Maven Central 上实际存在的最后一个版本 1.11.0）；出现二进制或源码不兼容的变更时构建失败，兼容的新增不算。CI 上先以只出报告的方式运行。首次真实对比就发现了 1.11.0 以来的一处不兼容变更：`AstWatermark.setText(String)` 被移除。恢复它还是作为破坏性变更接受，待用户裁定；裁定之前该 profile 在本地和 CI 上都会报出这一项。
2. **版本一致性由 `VersionCheck` 把关，基线规则是「合法版本号且不高于工程版本」。** 最初写成「基线不等于工程版本」，但一个版本发布之后、下一次改版本号之前，基线恰好应该等于工程版本，那条规则会让发完版之后的门禁一直红。这个仓库里 1.12 到 1.15 的版本号都改过却从未发布，所以基线只能跟踪真正发布过的版本，由人在发布之后更新。工程版本与基线都要求是 `x.y.z` 形式。规范 §14.1 里「README 只写已发布版本」与「三处版本一致由门禁检查」原本互相矛盾，改为「版本号只在准备发布时才改，所以 README 上的版本就是已发布或即将发布的版本」。
3. **CI 矩阵相对 D1 的调整。** macOS 不再跑全量：`macos-13` 已退役，改用 Apple Silicon runner + Zulu 8，首次跑绿之前只观察、不阻断；增加 Linux 的编译 + JUnit，增加 Maven 任务验证 `pom.xml`。D1 里「JDK 8 × (windows, macOS) 跑全量」的安排到此被取代。

**D27 补充裁定 · 测试分离第 0 期（2026-12-07）**

1. **测试类命名 `<类名>Test`**。规范 §12.1 原写 `<类名>Check` 是笔误：`run-checks.py --junit` 和 Maven 默认的测试发现模式都是 `*Test`，现有测试也都是这个命名。
2. **开发期检查统一走 `swing.element.checks` 开关**（默认跟随 `-ea`）。产品代码里不再有 `assert`，由 `RuntimeAssertCheck` 把关；必须生效的检查改成显式异常（`AstQrCode` 的布码不变量、`AstTreeSelect` 的搜索框查找）。
3. **`AnimatedPopup.setVisible(true)` 抛 `UnsupportedOperationException`**。原来不开 `-ea` 时是静默空操作。全库没有任何内部路径这么调用，外部使用方也只调 `setVisible(false)`。
4. **缺键返回键名并告警一次**。`AstMessages.get` 的 javadoc 约定「永不抛」，原来在 `-ea` 下却会断言失败。告警现在直写 `System.err`，批次二迁到 `AstLog`（迁移时保持 `[AstMessages]` 前缀，或同步改门禁）。缺键的发现挪到门禁，分两道：源码里直接写在实参上的字面量键由 `I18nKeyCheck` 静态查；键由变量拼出来、静态查不到的，靠自检运行期的告警——`run-checks.py` 见到自检输出里有缺键告警就判失败（语言监听器自己抛异常的告警 `locale listener threw` 不算——自检里故意注入抛异常的监听器是容错用例）。执行中纠正的一点：原设想「实参是变量的键由各组件自检的文案断言覆盖」不成立——那些自检是拿同一个键的两端做比较，缺键时照样通过。
5. **新登记一处存量例外**：`framework/AstAbstractComponent` 静态初始化调用 `ui.AstScrollBarUI.installGlobally()`。写 §2.1 时漏登了。长期的解法是把 `AstScrollBarUI` 下沉到 framework、ui 包留一个废弃的薄别名，排到触碰这个类的时候做。
6. **冒烟检查只断言不抛异常**，不做像素断言，这样它不依赖字体栅格，能在多个 JDK 和无显示环境上跑。无显示环境下构造不了的组件单独计数，不算失败。执行中的结果与裁定：
   - 首跑发现四处缺陷并修掉（`AstCloseButton`、`AstSplit`、`AstChecklistCard`、`AstIqcCard`，见 CHANGELOG）。并补 JUnit 回归测试 `AstCloseButtonTest`、`AstAbstractComponentTest`。
   - 组件目录里有一批条目登记在冒烟检查的不参与清单里，逐条写明原因：不是组件的封装类、没有公共构造器的工具类，以及带必选构造参数、反射工厂合成不出实参的组件。最后这一类是工具的限制，不是组件的缺陷；改善工厂采样、把这批组件纳入冒烟另行安排，不在本轮做。
   - 三处空指针的共同根因——`AstAbstractComponent` 在构造器里把 `this` 注册成主题与语言监听器，子类构造抛出后残留一个半构造对象（弱引用，回收前一直在）——本轮不动，只在会抛错的钩子上加空值守卫；根因修法另行决定。
7. **执行中的工具裁定**：
   - `RuntimeAssertCheck` 跳过同一行内写完的空 `selfCheck`/`main` 声明（内部类的空覆盖会把扫描分界提前）；构造器、不带修饰符的方法这类正则认不出的声明也要重置「当前方法」，否则里面的 `assert` 会沿用上一个方法的 `assert*` 豁免。
   - `run-tests.bat` 自动发现 `*Test`，横幅由 DATA-LAYER 改为 JUNIT；快检在 `test/java` 有变更时补跑整套 JUnit——快检在没有其它检查可跑时原本会提前返回，补跑不能放在那个返回之后。
   - `run-checks.bat` 里不带失败门的编译行补上 `|| set /a FAILED+=1`（否则编译失败而 `out/` 里留着旧 class 时，单独跑 bat 会误报通过）。
   - `LayerBoundaryCheck` 取代 `CompositeBoundaryCheck`：依赖方向的检查从「基础四包不引用 composite」推广到五个包的全部产品代码（含全限定名的内联引用），存量例外登记在工具的 `EXCEPTIONS` 里，例外消失后必须删掉，否则报 stale。产品代码引用五个分层包之外的任何 `org.swelement.*` 也算违规（登记时为 0 处）。「产品代码到哪为止」的计算收进 `SourceScan`，与 `RuntimeAssertCheck` 共用同一份规则。
   - `run-checks.py --junit` 改为从 `*Test.java` 源文件推导测试类清单，与 `run-tests.bat` 对称——`out-test` 里留着已删除测试的旧 class 时不再被跑。`run-tests.bat` 编译 `test/java` 下的全部源文件。

**落地记录 · API 差异项与 CI 首跑（2026-12-07）**

1. **`AstWatermark.setText(String)` 恢复为重载**（「执行中发现并一并处理的三件事」第 1 项里待裁定的差异）。
   这个方法是 1.11.0 发布的换水印文字口；W15-T3 加多行水印时把签名换成了可变参 `setText(String...)`，没有留
   旧签名。源码调用不受影响（可变参吃单参），按 1.11.0 编译的使用方升级后运行期抛 `NoSuchMethodError`——用
   1.11.0 的 jar 编译一个探针，对着修复前后的类各跑一次，结果如此。用户询问了这个方法的作用，尚未裁定。恢复它属于
   兼容的新增，符合 §9.3「公共方法的删除和签名更改只在主版本号里做」，所以先行恢复：单参重载委托给可变参版，
   校验口径一致，由 `AstWatermarkTest` 钉住。如果要改为接受破坏性变更，删掉这个重载即可。连带的影响：两个重载并存后，字面量
   `setText(null)` 不再能编译（重载有歧义）；它原来在运行期就会抛 IAE，没有可用的代码受影响。
2. **CI 的 Windows 作业首跑即败，根因是 Python 工具的输出编码。** 四个 Windows 格都在第一条中文进度行上抛
   `UnicodeEncodeError`，任何检查都没跑：输出被管道接走时 Python 按系统区域选编码，英文 Windows runner 是
   cp1252。开发机全局设了 `PYTHONUTF8=1`，所以本地从没暴露；Linux 与 macOS 的默认编码是 UTF-8，所以只有
   Windows 红。修复：`tools/` 下会打印中文的六个脚本和 `docs/generate-offline.py` 启动时把标准输出和标准
   错误切到 UTF-8；本机把输出编码强制成 cp1252 复现后验证。规范 §14.2 据此补一条。作业日志的下载需要仓库
   管理员权限，取证的办法是在一个用完即删的分支上把各步骤日志的尾部写成检查运行的输出，再用公开接口读出来。

3. **编码问题解决后，runner 上的全量门禁有 6 项失败，逐项定位后处理如下。** runner 是 Windows Server 2025，
   系统语言 en-US，默认字符集 Cp1252，JDK 是最新的 Temurin 8u514；本机是中文 Windows、8u311。字体经排查
   不是原因（runner 上同样解析到微软雅黑，度量一致）。从清华镜像取来 Temurin 8u514（SHA-256 与 Adoptium
   公布的一致），在本机复现了其中与 JDK 相关的两项。
   - `AstMessages` 是产品缺陷：没有语言包的语言按 JVM 默认语言回落，英文系统上拿到英文。按取值链的本意
     改为直接回落基础包（`ResourceBundle.Control.getFallbackLocale` 返回 null），检查并入 `AstMessagesTest`。
   - `AstCrudPage`、`AstMasterDetailView`、`AstWorkOrderReportPage` 是自检的问题：截获 `System.err` 时按平台默认
     字符集编解码，中文全成 `?`。改为显式 UTF-8。产品直接往 `System.err` 打印的中文在 Cp1252 的平台上同样
     会变成问号，这一条归批次二的日志整改。
   - `AstIcon` 与 `AstLineChart` 是自检按 8u311 的栅格校准得过严：8u514 的抗锯齿描边结果与 JDK 26 一致、
     与 8u311 不同（同一条圆头线，8u311 的像素覆盖与解析几何吻合，8u514 偏细）。左右箭头的镜像比对改为
     容 1px 栅格抖动：正确的图标在 8u311、8u514、JDK 26 上都是 100%，方向画反的负例在 60% 以下。标签墨迹
     判定的 alpha 阈值由 200 降到 128：两种 JDK 下簇的划分一致。

   规范 §12.3 据此补一条：自检不依赖运行机器的系统语言、默认字符集和 JDK 小版本。留给后续的两件事：现代
   JDK（11、17、21）上还从没跑过全量自检，目前只跑 JUnit 与离屏冒烟；CI 的 JDK 8 不钉小版本，跟随最新。

**GitHub 镜像首次全绿（2026-12-07）**：提交 `eaae261c` 的八个作业全部通过——Windows 的全量门禁与 JDK 11、17、21，Ubuntu 的 JDK 8、17，macOS 的 Zulu 8，以及 Maven 任务。`README.md` 的徽章换成工作流状态，规范 §14.2 里「首次跑绿之前仍是固定图片」的过渡期条款到期删除。

**macOS 观察通道拆成独立工作流（2026-12-07）**：提交 `92193c17` 的运行里，macOS 格排队约 15 分钟后被
平台取消（注解：The job was not acquired by Runner of type hosted even after multiple attempts；
macOS arm64 runner 容量紧张），`continue-on-error` 不覆盖「被取消」，整次运行被判失败、徽章变红，
其余七个作业全部通过。D27 裁定 3 的本意是 macOS 只观察、不阻断，放在矩阵里做不到不阻断，所以把它移到
`.github/workflows/ci-macos.yml`，步骤不变。首次跑绿已在提交 `eaae261c` 上记录（Zulu 8 能装在
macos-15 上，JUnit 与离屏冒烟通过）。规范 §14.2 相应改写。

**发布脚本的签名前置条件（2026-12-08）**：1.16.0 发布时，`python tools/release.py build` 在 PowerShell 里报
`gpg not found in PATH`。根因有两个。其一，`make-central-bundle.py` 只在 PATH 上找 gpg，而开发机唯一的 gpg 是
Git for Windows 自带的（git 安装目录下的 `usr/bin`），写进系统 PATH 的只有 Git 的 cmd 目录——所以 1.11.0 在
Git Bash 里签得成，换到 PowerShell 就不行。其二，签名的前置条件排在清空 `dist/`、编译打包之后才检查，
产物全部重建完才报错。之前发布演练都带 `--skip-sign`，不覆盖签名；签名只在 Git Bash 里走通过，在 PowerShell
和 cmd 里从没试过。处理：gpg 依次从环境变量 `GPG`（按可执行文件的规则解析，指向跑不起来的文件时以退出码 2
报错）、PATH、git 安装目录的 `usr/bin` 里找；`make-central-bundle.py` 新增 `--check-signing`（只检查、不产出），
`release.py` 的 `build` 在清空 `dist/` 之前、`<版本号>` 的用法在改版本号之前先跑它，缺项时以退出码 2 退出。
新增 JUnit 检查 `ReleaseSigningPrereqsTest`：用临时的 gpg 桩和干净的环境变量驱动脚本，不接触真实钥匙串——
子进程的 PATH 里不放系统目录，因为 Linux 的 CI runner 自带 gpg。另在一次性钥匙串里用真实的 gpg 把签名构建
从头跑了一遍：新开终端的 PATH（没有 gpg、有 git）下构建成功，签名验证通过。没有做的：不校验口令是否正确，
只查环境变量在不在，口令错了仍要到签名那一步才报错。规范 §14.1 和 CONTRIBUTING 相应补充。

**反射工厂的构造参数合成（2026-12-08）**：离屏冒烟此前把 32 个目录条目登记在 `SmokeCheck.SKIP` 里，
理由是「构造必选参数合不出，工具限制，非组件缺陷」——但正是这些带校验的组件最需要在多个 JDK、多个
主题下绘制一遍；MCP 和命令行的 `render` 对它们同样报错。工厂只会在无参构造缺失时给稀疏默认值
（空串、0、null），构造器要求非空标题、列数至少为 1、`min < max`、至少一个节点时一律被拒。
处理：稀疏默认值被拒后再试富默认值（最小的非空值，按泛型参数类型取，库内类型递归合成、深度上限 3）；
参数之间有约束的七个组件登记定向样本。取舍三条。其一，稀疏层的取值规则不变——`UiRenderTool.selfCheck`
是门禁项，钉着 `sampleOf` 的若干行为，富默认值另起一个函数。其二，定向样本排在稀疏默认值之前：
`AstSankey` 用空数据能构造、要到绘制才失败，排在后面永远轮不到它。其三，三步都被拒时抛稀疏那一层的
异常——富默认值失败的原因（某个参数的类型合不出来）对调用方没有诊断价值，构造器自己的校验消息才有。
写测试时发现一个潜在缺陷：稀疏层的 `sampleOf` 有深度上限，但采样失败回落到 `defaultArg` 会从深度 0
重新开始，上限形同虚设——构造参数是自身类型且拒绝空值的库内类会让它 `StackOverflowError`。扫描全部
产品类，没有一个类的公共构造以自身类型作参数，所以现状下踩不到；但富默认值层排在稀疏层之后，不补
这道防环它就永远轮不到。补法是两层共用一个「正在合成中的类不再递归」的标记，`sampleOf` 的取值规则
不动。验证：改动前后对全部产品类各录一份工厂的结果逐个比对，`sampleOf` 的结果变化为零，`instantiate`
的结果只在预期的目录条目上变化；这些条目全部通过冒烟练习，命令行逐个 `render` 正常退出；本机两份
JDK 8 和 JDK 26 上离屏冒烟全绿，其余 JDK 与平台由 CI 覆盖。`SKIP` 的口径随之收紧为两类：不是
`JComponent` 的、没有公共构造器的；JUnit 的 `UiRenderToolTest` 按此检查这张表，今后合不出构造参数
先补工厂。设计文档 `docs/superpowers/specs/2026-12-08-reflection-factory-sampling-design.md`。

**`AstScrollBarUI` 下沉到 framework（2026-12-08）**：D27 的分层清单漏登过一处例外——基类 `AstAbstractComponent`
在每个组件的构造器里调用 `ui.AstScrollBarUI.installGlobally()`（2026-11-30 为了暗色主题下的滚动条开箱即用
而加），`framework` 反过来引用了 `ui`。当时的登记写明长期的解法是把 `AstScrollBarUI` 下沉到 `framework`、
`ui` 包留一个废弃的薄别名，这次照此落地：实现原样搬到 `org.swelement.framework.AstScrollBarUI`（自检的断言
逐条不变），基类改调同包的新类，`LayerBoundaryCheck` 的例外和规范 §2.1 的条目一起删掉。
`ui.AstScrollBarUI` 保留为 `@Deprecated` 的转发类：它只靠 `createUI` 和私有构造器对外，没有可以继承的
实例，所以做不成 `AstListPage` 那种「继承新类」的薄别名，只能逐个方法转发；六个公共静态方法原签名保留，
父类仍是 `BasicScrollBarUI`，公共 API 面没有增减。取舍两条。其一，声明一处行为变更：`installGlobally()`
往 UIManager 里放的是实现所在的类名，滚动条的 UI 从此是 `framework.AstScrollBarUI` 的实例，
`getUI() instanceof org.swelement.ui.AstScrollBarUI` 不再成立——要让旧类型继续成立，framework 就得反过来
继承 ui，分层修不了。其二，组件目录仍以 `ui.AstScrollBarUI` 收录这个组件：目录只收 `ui`、`composite` 两层，
门禁改为跑实现所在类的自检，`CatalogGen` 里加一条清单别名（`ui.AstScrollBarUI` →
`framework.AstScrollBarUI`），`components.json` 字节不变；`run-checks.py` 的 `--discover` 不再把别名报成
「未入清单」，`quick-checks.py` 用同一张表——改到别名文件时跑的是实现类的自检。门禁项、文档页和
聊天列表文档里的示例改从 `framework` 包引入。检查：新增 JUnit `AstScrollBarUITest`（基类装的是
framework 的实现、旧名的六个方法都转发、旧名仍标废弃且不可实例化）。

**构造失败不留孤儿监听器（2026-12-08）**：基类构造器先向主题、语言两个注册表登记自己，再跑子类构造体；
子类构造器校验参数抛异常时，构造了一半的对象留在表里继续接收广播，直到被回收。2026-12-07 冒烟分诊给
`AstSplit` 等三个组件的回调加过判空守卫，治的是症状。这次治根：基类加 `failConstruction`，构造器校验失败
先摘监听再抛。取证时发现范围比最初设想的大——只看构造器体里的 `throw`（88 处）不够：构造器把参数交给
setter、辅助方法的，异常抛在方法里；还有缺显式校验抛 `NullPointerException` 的、把参数交给 Swing 构造器的。
运行期普查把每个带参公共构造器拿坏实参真调一遍才看清全貌（整组都坏不够，要逐个参数单独放坏），普查因此
留下来当检查，写进 `AstAbstractComponentTest`，取代原来那三个只钉着守卫的用例。取舍三条。其一，校验写在
setter 里时，构造器在调用处包一层 `try/catch` 原样重抛：不把校验抄一份（两份规则会漂移），也不在 setter 里用
`failConstruction`（构造完成之后 setter 失败，不该把活着的组件摘出注册表）。其二，`AstSelect(String[])`、
`AstTabs(String[], int)` 补上 `null` 校验，异常从 `NullPointerException` 变成 `IllegalArgumentException`——
规范 §9.2 本来就这么要求，按行为变更记进 CHANGELOG。其三，规范 §9.4 要求触碰大文件时顺手抽一个内聚类，
这次是逐行的机械替换、铺开近六十个源文件，没有夹带重构，留给单独的批次。三个组件回调里的判空守卫保留，
作为兜底。设计文档 `docs/superpowers/specs/2026-12-08-construction-failure-leaves-no-listener-design.md`。

**日志门面 `AstLog` 与文案两处同步（2026-12-08）**：规范 §10、§11 自 2026-12-07 起标着「迁移中」，这次落地。
设计文档 `docs/superpowers/specs/2026-12-08-astlog-and-two-place-i18n-design.md`。取舍六条。

其一，行格式和级别。`AstLog` 每条日志一行：`[级别] 来源: 消息`，原来两种写法（`[AstXxx] 消息`、`AstXxx: 消息`）
的行首前缀变成「来源」，消息正文不动。库兜住一个异常、替使用方做了降级决定的打 `warn`；丢了工作的（后台任务
失败、上报的条目没有入列、动画监听器被摘出时钟）打 `error`，原来紧跟的 `printStackTrace` 并进同一次调用。
被隔离的单个监听器异常仍然只打一行、不带栈轨迹——`AstFormDialog`、`AstSelect` 等处的注释写明了原因：异常
首行会被 `UiVerifyTool` 的疑似失败行扫描误收。行格式变了，按行为变更记进 CHANGELOG；自检里断言告警行文字的
四处随之改掉。

其二，默认输出端每次现取 `System.err`，不缓存：自检和 JUnit 靠临时换掉它截获输出，缓存了就截不到。全库只有
`AstLog.StderrSink` 这一个类体直接读 `System.err`，新门禁 `LogDirectWriteCheck` 的唯一豁免就钉在它的类声明上，
声明找不到时报「豁免点失效」，不让豁免落空。

其三，编码。先前的设想是固定 UTF-8，实际定为：目标编码取 `System.err` 自己的编码（JDK 18 起的
`PrintStream.charset()`，更早的 JDK 取平台默认字符集），编不了的字符转义成「反斜杠、u、四位十六进制」，
编得了的原样交给 `System.err`。固定 UTF-8 会给按 GBK 显示的中文 Windows 控制台添乱；取输出流自己的编码，
能显示中文的环境里观感不变，编不了的环境里信息不丢（不变问号）。系统属性 `swing.element.log.encoding`
可以指定编码，`swing.element.log.level` 定启动阈值（类初始化时读一次，缺省 `info`），取代原来挂在 `ac.debug`
属性下的两处调试打印。

其四，删代码内嵌的 `DEFAULTS` 表和与基础包同内容的 `messages_zh_CN.properties`，取代早先「任何情况下不
出现裸键，中文默认」的裁定。理由：打包已经拷全部资源文件并在验收里断言（D27 裁定 4），资源缺失是打包或
部署的错误，应当暴露。现在资源包整个不在类路径上时界面显示键名，并每个进程打一条 `error` 说明原因；
`zh_CN` 与基础包逐键取值相同由 JUnit 钉住。

其五，执行中发现 `AstDialog` 有两处产品直写藏在分界之外：卡片内部类在文件中部重写了实例方法 `selfCheck()`，
而三个静态门禁共用的 `SourceScan.productCodeCut` 把「第一个 `selfCheck` 声明」当作产品代码的终点，后面
真正的产品代码（确认回调、关闭守卫）跟着被划到了自检一侧。规则收紧为只认顶层的 `selfCheck`/`main`，嵌套
类型里的方法体由新加的 `nestedTestBodies` 给出、扫描时跳过；顺带关掉「花括号分两行写的空方法体被当成
分界」这条已知限制。全库排查：首个 `selfCheck` 是实例方法的有 120 个文件，后面都另有静态的测试入口；
分界落在嵌套类型里的只有 `AstDialog`、`AstSelect`、`AstKpiBoard`、`AstCollapse`、`AstNotification` 五个，
多露出一段产品代码，`RuntimeAssertCheck`、`LayerBoundaryCheck` 在新规则下仍是绿的。（第一次排查报的是
109 个和四个：普查脚本把匹配锚在行首，漏了 `@Override protected void selfCheck() { … }` 这种写法，
评审指出后按门禁自己的匹配规则重数。）分界规则的回归用例内置在 `LogDirectWriteCheck` 里（九条，源码在
内存里），每次运行先过用例再扫真树——规则被改坏时三个门禁一起变瞎，所以让它自己先红。评审又补了两条
用例，各带一处修正：左花括号写在签名下一行的空方法体原先被当成非空（声明文字被算进了方法体）；Tab 缩进
原先被当成顶层。没有方法体的声明（`AstAbstractComponent` 的抽象 `selfCheck()`）仍按分界算，它后面是
自检辅助方法，与收紧之前一致。

其六，记下一个既有隐患，本批不修。`ResourceBundle` 的缓存键只含（包名、语言、类加载器），不含 `Control`
（JDK 8 源码 `CacheKey.equals` 核对过；写新用例时用默认 `getBundle` 读了一次基础包，原有的用例随即变红，
才查出来）。应用若抢在库之前用默认 `ResourceBundle.getBundle` 读过本库的文案包，JDK 8 上默认 `Control`
按 ISO-8859-1 读出的那份进了缓存，库的 UTF-8 `Control` 会命中它，界面上的中文变成乱码。可行的修法是让
`AstMessages` 经一个私有的类加载器垫片取资源，把缓存键和应用的隔开；排在批次二 · 5 之后评估。
**评估结论（同日，批次二 · 5 完成后）**：修。波及面收窄到 JDK 8（Java 9 起 JEP 226 把 properties 包
默认编码改成 UTF-8，默认 `Control` 读出来就是对的），但库承诺 JDK 8 可用，隐患在库侧收口：
`AstMessages.loader` 默认值换成私有垫片（匿名子类、父委托到真实加载器），缓存键按加载器同一性
隔离，应用污染的条目命中不到库的查找。检查用独立 JVM 的探针复现（基础包缓存槽全语言共享、
先到先得，套件里其他用例会先把干净的装进去，同 JVM 演示不了——第一次在套件内写污染用例
因此空过，红是探针跑出来的）。设计文档 `2026-12-08-i18n-cache-shim-design.md`。

其七，门禁的盲区。测试入口之后才定义的类型和方法，三个静态门禁都不扫。评审在盲区里找到一处漏迁的产品
直写：`PrintUtil` 的打印预览面板（`PrintPreviewPane`，排在该文件的 `selfCheck()` 之后）渲染某页失败时写
`System.err` 再打栈轨迹，已改成 `LOG.warn("预览页 … 渲染失败", cause)`。随后把全库测试入口之后的代码
清点了一遍：除 `PrintUtil` 这一处，控制台直写都是自检代码（自检输出、`main` 的兜底栈轨迹、截获用的流）
和基准工具（`BenchRunner`、`UiLargeBench`）的结果输出——后者是数据不是日志，按工具看待。产品的控制台
直写就此清零，合计迁移 77 行、42 个文件。盲区本身不靠位置规则解决：测试辅助方法和产品内部类在源码上
没有可靠的区分特征。约定新写的产品代码（包括内部类）排在测试入口之前（规范 §12.4）。

其八，自检在英文 Windows 上的一次回归，评审发现，提交前修掉。`AstCrudPage`、`AstMasterDetailView`、
`AstWorkOrderReportPage` 的自检用显式 UTF-8 的流截获 `System.err`，再断言截获文本里有中文文案。迁移之后
日志行由 `AstLog` 编码：JDK 17 及更早的版本上它问不到 `PrintStream` 自己的编码，按平台默认字符集把编不了
的中文转义成反斜杠形式，截获文本里就没有原文了。本地用 JDK 8 加 `-Dfile.encoding=windows-1252` 复现，
三个自检都红（CI 的 windows-latest 正是这个环境）。修法是在这三处截获期间把 `swing.element.log.encoding`
设成 UTF-8、截获完复原，让日志的编码与截获流一致。没有选「给自检的运行器统一加启动参数」：运行自检的
入口太多（批处理、两个 Python 入口、CI、MCP 的单组件自检、发布验收），漏一个就红。`AstLog` 在 JDK 17
及更早的版本上的回落行为不变。规则写进规范 §12.3。

其九，删除的资源在老构建目录里留了旧拷贝。`messages_zh_CN.properties` 从 `src` 删掉之后，`out` 里的
那份不会被 `build.bat` 和门禁的资源拷贝清掉：`AstMessagesTest` 里「`zh_CN` 资源应不存在」的断言在有旧
构建的机器上会红，取值也会命中旧包。现在三处资源同步（`build.bat`、`tools/run-checks.py` 的
`ensure_resources`、`tools/quick-checks.py`）都先清掉 `src` 里已没有的 `messages*.properties`。

## 全局切换的线程契约（2026-12-08）

其一，规则。`ThemeManager.setCurrent`、`setDensity`、`AstMessages.setLocale` 三个进程级切换入口经新加的
`org.swelement.core.GlobalSwitch` 执行：调用线程是 EDT 或没有窗口正在显示时，在调用线程上同步执行（与
之前完全一样）；有窗口显示而从别的线程调用时，整个切换投递到 EDT、调用立即返回，并每个入口每个进程
告警一次，带上调用位置。「有没有窗口显示」看 `Window.getWindows()` 里有没有 `isShowing()` 的窗口，
任何 `Window` 都算（工具提示、吐司里也有组件在监听）。参数校验留在调用线程上，调用方接得到
`IllegalArgumentException`；「与当前值相同则不切换」和旧值的捕获挪到真正执行时判断，连续提交两次
切换不会用到过期快照。没有选 `invokeAndWait`：调用方持着 EDT 需要的锁时会死锁（`PrintUtil`、
`UiRenderTool` 的注释里都记着这类教训）。也没有只把广播投递出去、状态先改：切到一半时新主题已在生效
而组件还是旧的，比「稍后才生效」更难查。

其二，配套的线程安全。`ThemeManager.themes` 换成同步容器，`registerTheme`、`ensureDefaultTheme` 加
`synchronized`（多线程首访只注册一轮内置主题），`current`、`density`、`ThemeTransition.active` 声明
`volatile`；`ThemeTransition` 的快照只在 EDT 上截——不在 EDT 上就不截图直接切换，快照要画活着的组件树、
往里加覆盖层。`AstMessages.setLocale` 的清缓存和发布新语言挪进与 `get` 懒加载同一段临界区，
`get` 加载完发现语言已变就不落缓存、按新语言重载——原先并发的 `get` 会把切换前开始加载的旧语言包写回
缓存，把切换盖掉。

其三，自检的口径。门禁（`tools/run-checks.py`）见到 `GlobalSwitch: ` 的告警行就判失败，与缺键告警同一
个通道。主线程上切换、当时有窗口显示、之后立刻断言的自检会因此被点名，逐处把「切换 + 断言」包进
`invokeAndWait`。合法的演练（故意从后台线程切换）自己接住 `System.err`。

其四，顺带发现，本批不修。基类的 `onThemeUpdated` 默认只 `repaint()`，`ThemeManager.setDensity` 与
`Density` 的类注释却写着「组件默认钩 revalidate+repaint 后按新梯重排」（`setDensity` 的 javadoc 里那句
不实的已随手删掉，`Density` 的保留作记录）：改密度之后已上屏的组件会不会重排，值得单独查证；
`AstAbstractComponent.addNotify` 的补发只跟踪主题和语言，不跟踪密度。

## 禁用态对比度统一 3:1 与唯一令牌收口（2026-12-09，批次二 · 6）

2026-12-07 裁定禁用态按对底 ≥ 3:1、禁用墨只取 `theme().getTextDisabled()`、loading 不算禁用态仍按 4.5:1。
本批完成全库存量整改，记录五处落地取舍：

其一，浅色令牌派生目标取对白底 **≥ 3.3:1**（`ElementTheme.ensureContrast(#C0C4CC, FILL_BLANK, 3.3f)` →
`#86898F`），而非卡在 3.0 或 3.1。按 2.5% 步进实算：3.0 得 `#909399`，在 `fillLight`/`fillBase` 上跌到
2.95/2.87；3.1 得 `#8B8E94`，在 `borderLighter` 上跌到 2.83；3.3 得 `#86898F`，覆盖全库全部浅色禁用底面
（`fillBlank` 3.51、`fillLight` 3.36、`fillBase` 3.27、右键菜单 hover 底 3.25、`borderLighter` 3.02），
对勾选+禁用白对勾也有 3.51，与常规文字 `#606266`（6.11）保持明显亮度分层（亮度差 0.128）。暗色
`#8D9095` 在暗色全 6 个状态面及菜单 hover 底上已达 3.09–5.85（主面 4.12–5.75），值不动。

其二，清退全部历史绕道与替身：手写灰 3 处（`AstCascader`、`AstSelect`、`AstTimePicker`）、借用
`getTextPlaceholder()` 4 处（`AstCloseButton`、`AstInputNumber`、`AstRate`、`AstTree`）、组件自派生
4.5:1 共 13 处（暗色分支 5 处：`AstCascader`/`AstSelect`/`AstTimePicker`/`AstMenu`/`AstTree`；双主题
7 处：`AstContextMenu`/`AstDropdown`/`AstPagination`/`AstRadio`/`AstSwitch`/`AstSegmented`/`AstSplitButton`；
以及 `PrintUtil` 预览按钮 1 处）、禁用态原用 `getTextRegular()`
（`AstButton`、`AstColorPicker`、`AstDatePicker`、`AstTimePicker` 触发框、`AstCascader` 触发框、
`AstTreeSelect` 触发框、`AstSelect` 单选显示区），以及 4 处禁用态触发图标（`AstTimePicker` 时钟图标、
`AstSelect`/`AstCascader`/`AstTreeSelect` 下拉箭头——目检前后对比图时抓出）。全库禁用态对比度断言统一
迁移到 3.0f，4 个组合件自检中镜像 `AstButton` 禁用口径的断言同步迁移。

其三，拆分三处耦合与三处审查抓出的渲染边界：`AstButton.setLoading(true)` 内部会调 `setEnabled(false)`，
而 `link`/`textStyle` 分支排在 `loading` 分支之前——改为先判 `loading` 走 `linkFg(type)`/`textStyleFg()`
（≥ 4.5:1），再判禁用；`AstSwitch` 拆出独立 `loadingInk()` 保旁注 4.5:1、滑块上的旋转加载标记对实际滑块底色
派生 ≥ 4.5:1、`inlinePrompt` 在淡出轨道上保持白墨以防对比度跌破 3:1；`AstFloatField` 保留 `dimmedTextColor()`
给启用态浮动标签（4.5:1），禁用态输入框、前导图标与浮动标签走 `getTextDisabled()`；`AstSegmented` 禁用态选中段
改用下沉底（暗色 `fillBlank` 5.75:1 / 浅色 `borderLighter` 3.02:1，修复暗色原叠加底 `#5C5D5D` 跌至 2.06:1）；
`AstTimePicker.TimePanel` 列表渲染器去掉禁用项 `c.setEnabled(false)` 并显式设底色（防 Swing `BasicLabelUI`
忽略 `foreground` 落回 LAF 默认灰，点击拦截仍由 `applySelection` 守卫）。

其四，顺手补齐 9 个内嵌 Swing `JTextComponent` 组件的禁用前景色（`AstInput`、`AstTextArea`、`AstInputNumber`、
`AstFloatField`、`AstSelect` filterable 模式、`AstMentions`、`AstPagination` 跳页框、`AstTransfer` 左右搜索框、
`AstMarkdown` 内嵌文本面板）：Swing 在 `setEnabled(false)` 时忽略 `foreground`，绘的是 LAF 默认
`TextField.inactiveForeground`（Metal 下为 `#B8CFE5`，浅色几乎看不清、暗色发亮失真）。现统一在构造器与
`onThemeUpdated` 中同步 `setDisabledTextColor(theme().getTextDisabled())`。

其五，顺带修复死工具 `tools/DocScreenshotGen.java`（删掉已随 Mac 主题退场移除的 `MacTrafficLights` 引用），
刷新 `docs/generated/tokens-light.json` 与发生禁用视觉变化的 4 张文档截图（`button`/`checkbox`/`radio`/`switch`-disabled.png；
`slider-disabled.png` 与空占位 `input-disabled.png` 未涉及禁用色变化，不无谓改动）。在明暗两主题各自真实底色（`#FFFFFF`/`#141414`）
下生成覆盖四类视觉变化的前后对比板，经用户目检确认后合入。设计文档
`docs/superpowers/specs/2026-12-08-disabled-3to1-design.md`。

## 语义无障碍基类与交互件角色（2026-12-09，批次三 · 3a）

其一，裁定回顾（AskUserQuestion 三项）：范围＝交互件先行——基类设施 + 28 个交互类（19 顶层 + 9 内部行类），
展示/composite 件的具体角色排批次三 · 3b；状态口径＝状态进 StateSet（勾选族选中态经 CHECKED 暴露、
开关同为 CHECKED，名称留纯内容）；NVDA 分工＝门禁断言 + 验收清单 + 演示页，实测由用户执行。

其二，RED 阶段实锤的事实修正（已回写设计文档）：JDK 8 的 `JComponent` 并未覆写
`getAccessibleContext()`，继承 `java.awt.Component` 的是字段直返默认 null——惰性创建只在
`JButton`/`JPanel` 等具体组件的覆写里。因此全库约七成组件（含全部 composite 与多数展示件）
此前对读屏完全不可见；基类覆写一次性拉活。另核实 JDK 8 `AccessibleRole` 无 SWITCH（63 常量），
`AstSwitch` 用 TOGGLE_BUTTON 近似。

其三，机制。`AstAbstractComponent` 覆写 `getAccessibleContext()` 惰性创建
`AccessibleAstComponent extends JComponent.AccessibleJComponent`（写回 JComponent 自带
protected 字段），提供 `accessibleRole()`（默认 PANEL）与 `accessibleName()`（显式
setAccessibleName 优先）两个钩子；`AstInteractiveComponent` 覆写为
`AccessibleAstInteractive implements AccessibleAction`：StateSet 在 super 基础上补
pressing→PRESSED、selected→`selectedAccessibleState()`（默认 SELECTED，勾选族覆写 CHECKED）；
动作 count=1、描述 `a11y.action.activate`、`doAccessibleAction(0)` 等价 `doClick()`。
ENABLED/FOCUSED 由 Swing 自动维护，无须手工同步。组件禁止再自覆写 `getAccessibleContext()`。

其四，名称口径变更（行为变更）：四族（Checkbox/Radio/TriState/Switch）名称去选中前缀——
选中态经 CHECKED 暴露、名称留纯内容，无标签时不再拼状态文本；TriState 半选无对应
AccessibleState，保留 `a11y.partial` 名称后缀；Switch 无旁注用中性 `a11y.switch`
（不随状态切换）。存量 selfCheck 的钉名断言按「只改已有断言」跟随新口径。

其五，顺手修复：`AstChart` 的旧覆写每次 `getAccessibleContext()` 都把 title 写回显式名，
会覆盖子类写点（`AstParetoChart` 的数据摘要名实测被清掉），迁移为名称钩子——显式写点优先、
无写点回落 title。五处内嵌原生输入件构造期设名：分页跳页框（`pagination.jumper.accessible`）、
命令面板搜索框与取色器色值框（占位提示即名，AstInput 同口径）、浮动标签（`AstFloatField`，
含 setPlaceholder 写点）、提及文本域（`mentions.field.accessible`）；`AstSearchInput` 经内嵌
`AstInput` 的「名称 = placeholder」机制覆盖（空 placeholder 不设名是其既有口径）。

其六，门禁与演示：两套 JUnit 契约测试共 14 用例（`AccessibilityContractTest`：角色映射表钉死、
目录全量非 null、动作等价点击、StateSet 跟踪、空白件名称、数据驱动名与内嵌件名；
`AccessibilityInnerRowTest`：九个内部行类经反射挖掘断言）。Showcase 新增「无障碍」演示分类
（`A11yPages`：语义说明 + 交互件 + 启用/选中态实时切换钮 + 验收指引）。NVDA 人工验收清单
`docs/testing/nvda-checklist.md`。规范 §3.8 去「迁移中」，注明 3b 范围。

## 展示件角色族级声明与旧覆写清零（2026-12-09，批次三 · 3b）

其一，裁定回顾（AskUserQuestion 四项 + 静态 API 三件移出扩表）：composite 22 页面容器统一
PANEL 零声明（基类默认即 PANEL，白名单断言钉住）；图表/图形族 CANVAS，AstChart 基类一处
声明、10 子类继承白得（JDK 8 `AccessibleRole` 无 CHART，自绘组件标准角色 CANVAS）；输入
例外族（非交互基类但可输入）宿主声明 TEXT（内层 `JTextComponent` 本就是 Swing 原生 TEXT，
宿主对齐一致）；浮层内层面板（Dialog 卡片、Message Toast、Drawer、RichTooltip、
ProgressOverlay）不动留 PANEL（容器角色收益有限）。另将 AstMessageBox/AstTooltip/
AstRichTooltip 移出扩表——三者是静态窗口 API 而非 JComponent，角色落点在内层面板，扩表只
收落在 JComponent 上的 AstPopconfirm（TOOL_TIP）。

其二，存量旧 `getAccessibleContext()` 自覆写 17 处全部清退，全库组件级自覆写清零（仅剩 3a
基类 AstAbstractComponent/AstInteractiveComponent 两处）。按旧覆写形态分三类迁移：A 类
读时写回型 7 处（AstBreadcrumb/AstCollapse/AstPageHeader/AstTable/AstTransfer/AstSteps/
AstTabs，与 AstChart 旧缺陷同型——每次读取都把派生名写回显式名、覆盖业务写点），名称派生
平移进 `accessibleName()` 钩子，覆盖缺陷随迁移消除；B 类读时派生型 3 处（AstEllipsis/
AstImage/AstDatePicker 内层 ShortcutItem），匿名 `getAccessibleName` 平移进钩子；C 类写点型
7 处（AstAlert/AstBarcode/AstQrCode/AstTag/AstStatistic/AstWizard 内层 ErrorRow/AstSkeleton）
改钩子派生（ErrorRow 保留 show() 显式名写点、只删覆写；Skeleton 全改钩子）。顺带修复 4 处
「改名不刷新」旧缺陷：AstBarcode/AstQrCode/AstTag 的 setText 与 AstStatistic 的 setLabel/
setValue 原先只在构造期写一次名，钩子每次取用即刷新，改名自动跟上。

其三，46 处族级角色声明（清退迁移顺带 9 处 + 其余展示件族级落地主批 37 处，映射表钉在契约
测试）：文本/标签族 LABEL（AstStyledLabel/AstMarkdown/AstTypewriter/AstBadge/AstEllipsis/
AstTag/AstStatistic）、AstDivider SEPARATOR、图形族 ICON（AstIcon/AstImage/AstAvatar）、
进度族 PROGRESS_BAR（AstProgress/AstCircularProgress/AstLoading/AstGauge）、AstTable TABLE、
AstTabs PAGE_TAB_LIST、列表族 LIST（AstChatList/AstTimeline/AstDescriptions 与 composite
三件 AstListPage/AstRecordList/AstFormList）、AstAlert ALERT、AstPopconfirm TOOL_TIP、
图表族 CANVAS（AstChart 基类一处声明 10 子类白得，直挂 AstDisplayComponent 的图形近似件
9 处各自声明，另 AstBarcode/AstQrCode）、AstModelStatus STATUS_BAR、输入例外族 TEXT
（AstInput 族 6 件声明，AstScanField extends AstInput 白得）、AstColorPicker COLOR_CHOOSER、
AstContextMenu MENU（AstMenu 先例）。继承白得另核两处：AstGauge 不挂 AstChart、须自声明
PROGRESS_BAR；ui.AstListPage extends composite.AstListPage、经 composite 声明白得 LIST。

其四，测试钉法双向钉死：`AccessibilityContractTest.expectedRoles` 从 3a 的 23 条扩到 80 条，
并加「非 PANEL 白名单」断言——ui 侧白名单 34 条（布局容器族 + 有意 PANEL 宿主），composite
22 页面按 FQCN 前缀放行（例外三件 LIST 不放行），白名单之外的目录条目 role 不得等于 PANEL，
漏声明钩子自动回落 PANEL 立即红，遗漏与漂移双向钉死。AccessibilityContractTest 11 用例全绿、快检 40/40 PASS。

其五，文档与验收：规范 §3.8 删「存量 17 处过渡豁免」句、改已完成口径；CHANGELOG 增 3b
条目；NVDA 人工验收清单 `docs/testing/nvda-checklist.md` 增补「E. 展示件」章节（统计数值
LABEL、进度条 PROGRESS_BAR、表格 TABLE、图表 CANVAS、分割线 SEPARATOR、警告 ALERT 的
到达播报抽查，展示件多不可聚焦、走对象导航）。设计文档
`docs/superpowers/specs/2026-12-09-accessibility-3b-design.md`。
## 进度条值进无障碍面与 3b 递延收尾（2026-12-11，递延小批）

其一，来源。3b 终审递延项三件：AstProgress 当前值未进无障碍面（NVDA 清单 E2 如实记录过
「读到裸进度条即通过」）、设计 §4 表缺右键菜单行（AstContextMenu → MENU 只在测试精确钉与
代码声明，表外）、AstCollapse/AstSteps/AstTransfer 三处批四十七孤儿 javadoc（3b 迁移按
「逐字保形」未动）。

其二，AstProgress 值进名称的口径。延用 3a 的 AstSlider 先例——语义名 = 当前值（`a11y.value`
键），经基类 `accessibleName()` 钩子读时派生：`setValue` 后读屏下一次取用即拿到新值，无须
写点联动（写点模式正是 3b 清退掉的旧缺陷形态）。角色 PROGRESS_BAR 不变（3b 已声明）。契约
测试加独立钉 `progressNameExposesCurrentValue`（构造 → setValue(40) 断言含 40 → setValue(80)
断言含 80，RED→GREEN）。

其三，纯文档项。设计 §4 表补「右键菜单 AstContextMenu → MENU（AstMenu 先例）」行与
2026-12-10 终审补钉对账；三处孤儿 javadoc 归位到真实宿主（getItemCount / getStepCount /
getSelectedKeys），纯注释搬移零行为。

## B2 令牌纪律收敛：明暗冲突的取舍（2026-12-26，基础层批次 B2）

其一，口径复核。报告 §7 的「57 处 / 15 类」是「产品代码段全部 `new Color(...)` 字面量」的宽口径
（把 selfCheck 夹具与图表加速校准探针也算进去了）。按「产品绘制路径」复算：产品段 `new Color(`
站点 120 处，其中 79 处是既有 token 色的 α 重组（不是硬编码）、8 处实为 selfCheck 夹具
（AstTable 4 / ChartExportUtil 3 / ReportExporter 1），全字面量真实产品站点 33 处（黑色系 18 = 透明 14
+ 带 α 黑 4 / 白色叠加 4 / AstColorPicker 预设 10 / AstLoading 全屏亮纱 1）。本轮实际收口 15 处字面量：
AstAvatarGroup 色环 6、AstChart 校准探针 4、LinearColorScale 预设 3、AstTextArea 禁用描边 1、
AnimatedPopup 弹层描边 1。

其二，**缺陷修复裁定（2026-12-26 用户确认：保留修正、接受暗色 1.259% 差异）**。「明暗单源」与
「像素零变化」在暗色下不能同时成立：AstTextArea 禁用描边从固定 #E4E7ED 改为
`theme().getBorderLight()`，light 逐位不变（#E4E7ED），dark 由 #E4E7ED 变 #414243（420×260 探针
实测 1375 px / 1.259%）。裁定按**缺陷修复**记：禁用态对比度虽被 WCAG 1.4.11 豁免，但豁免 ≠ 允许
色值错误——#E4E7ED 在深色底上是刺眼亮边，暗色必须走主题边框色。同源先例：AstInput 禁用描边早于
Wave3 已被 token 化（`AstInput.java` 有同款回归断言）。其余 14 处 light/dark 均逐位不变。
配套：AstTextArea selfCheck 增「禁用描边明暗双主题 = borderLight」像素回归断言，防止回潮；
未取「`isDark() ? 旧字面量 : token`」双分支方案（像素全不变但把硬编码留在代码里）。

其三，新增 token 的理由。`ElementTheme.chipRingAccent()`（固定值 #8E71D1）——头像组色环第 6 档是
**身份色**（成员配色不随主题改），且该值无等值派生式（与 chartSeriesFallback 紫 #8E44AD 不同）；
为满足「像素零变化 + 色值离开组件」两条硬约束，落成 token 固定值。槽 0..4 仍走
`typeColor(0..4)`，品牌主题下随类型色联动。

其四，例外与延后。AstColorPicker 预设十色登记为「产品语义色」例外（可选色清单必须与主题无关，
主题化会改业务选色语义）；`new Color(0,0,0,0)` 透明与黑白叠加（AstImage / AstTour / AstMessageBox /
AstAffix / AstSegmented 等）登记为「主题中性惯用法」例外；AstLoading 全屏亮纱 #E9EBEF@70% 延后——
它已有 dark 分支，单源化需在 Theme 接口新增遮罩 token，属主题 API 扩展，超出本批边界。
