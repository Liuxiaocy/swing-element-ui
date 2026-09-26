# i18n 全量 key 化立项评估（评估报告，非实施——零生产代码改动）

日期：2026-09-27
状态：评估报告（待决：是否启动全量迁移、是否废止 Ruling-1 豁免）
来源：P1-E（2026-09-24-i18n-design.md）收官后「全量 88 文件迁移」未排期；阶段三 B3 Ruling-1（新组件文案中文直写、键位迁移随后续批次）与 mes-roadmap 需求基线 §2.4「台资/外资硅片厂中英双语常为合同级硬需求」存在张力，需本报告裁决。
方法：全库 grep + 注释剥离 + 断言域（assert/selfCheck/throw 语句域）识别的分类统计脚本，@380ad1f 现场勘案，残留项逐条人工复核（脚本先机器分类，再对全部 UI 候选逐条读源定级）；本文档为唯一交付物，不动任何生产代码。
规范地位：本文不覆写任何既有 spec；`component-design-guidelines.md` 仍是法（尤其 §可访问性/几何契约/文本省略规则），本报告所有结论以其为约束。

## 1. 现状盘点（勘案数字）

### 1.1 既有 i18n 基建（P1-E 已生效，非从零起步）

- `AstMessages`（framework/util）：ResourceBundle 承载 + UTF-8 Control（JDK 8 适配）+ Locale 切换 + 三级回落（目标语言 → 基础包 zh-CN → key 本身，永不抛）+ `getFmt` MessageFormat 参数化。V1 语义：`setLocale` 后新取值生效，**已渲染组件不自动刷新**（V2 另立项）。
- 资源包 3 件：`messages.properties`（基础包=zh-CN）/`messages_zh_CN.properties`/`messages_en.properties`，**18 键 × 3 包键位一致**（common.title.* 4、messagebox.button.* 2、pagination.* 3、empty.default、form.validation.* 6、pareto.legend.* 2）。
- 消费方 **6 文件 / 33 处调用**：AstMessageBox（4 标题+2 按钮）、AstPagination（3）、AstForm（6 条校验）、AstEmpty（1）、AstParetoChart（2）、AstSelect（getLocale 用于筛选匹配）。

### 1.2 硬编码中文字面量全量分布（注释剥离后按语句域分类，7147 处）

| 区域 | 用户可见 UI | selfCheck/断言 | 异常消息 | demo/夹具 | 合计 |
|---|---|---|---|---|---|
| ui/（96 组件类） | **114**（28 文件） | 4817 | 28 | 24（sample()/demoTree() 等夹具助手） | 4983 |
| framework/ | 56（3 个 bench 架） | 91 | 3 | 0 | 149 |
| chart/ | 0 | 576 | 0 | 0 | 576 |
| core/ | 0 | 175 | 1 | 0 | 176 |
| demo/ | 0 | 119 | 8 | 1136 | 1263 |
| **合计** | **170** | 5778 | 40 | 1159 | **7147** |

**不在 i18n 范围（明确排除）**：selfCheck 断言文案 5778 处（含 146 处 `ElementTheme.assertContrast` 对比度断言标签——`java -ea` 才生效，非 UI）；demo/ 演示数据 1136 处（业务数据语义，业务自负责）；framework 三件开发 bench 架（UiLargeBench/BenchRunner/MemoryProbe，56 处，开发者诊断输出）；异常消息 40 处中的内部类（如 AstTableCore ParseException「不是有效数字」——解析内部口径，用户可见的是下述粘贴拒绝消息）。

### 1.3 用户可见 UI 文案清单（i18n 真实 backlog：**114 处 / 约 92 个 distinct 串 / 28 文件**，§1.3 逐组件数为全文批级汇总的基准）

| 类别 | 组件（处数） | 代表串 |
|---|---|---|
| 表格交互 | AstTableCore（10）、AstTable（1） | 筛选弹层「包含…/确定/清除/筛选」；粘贴拒绝「粘贴被拒绝：第X行第Y格…类型不符」「粘贴失败：剪贴板内容不可用」；合计行「合计」 |
| 上传 | AstUpload（12） | 「拖拽文件到此处，或点击选择」「选择文件」「清除已完成」「重试/等待/已取消」「N 已完成」「失败：」「传输失败」 |
| 日期时间族 | AstDatePicker（12）、AstCalendar（8）、AstTimePicker（4）、AstCalendarHeatmap（4） | 星期表头「日一二三四五六」「%d 年 %02d 月」「至」「时/分/秒」「选择日期」 |
| 导航/流程 | AstWizard（5）、AstBreadcrumb（0——直写仅断言标签）、AstMenu（0） | 「上一步/下一步/完成」「向导步骤：」 |
| 反馈/面板 | AstAlarmPanel（10）、AstDescriptions（4）、AstNotification（0）、AstAlert（0） | 「确认」「未确认 N」「无报警」「报警」；可访问名「报警面板：未确认X条，共X条」「描述列表：N项」 |
| 表单校验（漏网） | AstForm（1）、AstDynamicForm（2） | DateRule「日期格式应为 yyyy-MM-dd」（六条已键化、第七条漏）；「必须勾选」「格式不正确」 |
| 图表 tooltip 术语 | AstControlChart（4）、AstBoxPlotChart（5）、AstCandlestickChart（5）、AstWaterfallChart（3）、AstPieChart（3）、AstRadarChart（3）、AstScatterChart（1）、AstWaferMap（1）、AstParetoChart（2） | 「值/判异/违规：/正常」「最小值/中位数/最大值/异常点」「开/高/低/收/涨跌幅」「合计/增量/累计」「占比」「暂无数据」（直写，未复用 empty.default）「维度 N」「大小」「基线:」 |
| 选择/穿梭 | AstSelect（3）、AstTransfer（3）、AstCascader（1） | 「无匹配数据」「已选 N 项」「列表/已选/无数据」「请选择」 |
| 基础件残留 | AstButton（2）、AstDialog（2）、AstMessageBox（2）、AstScanField（1） | 「加载中」默认 loading 文案；AstDialog 默认按钮「确定/取消」直写（未复用 messagebox.button.*）；MessageBox QUESTION 态「确认」+ 兜底「消息」（titleFor 残留） |

### 1.4 P1-E 首批的漏网残留（同组件内直写与键化并存——一致性债务）

AstMessageBox QUESTION/兜底（2）、AstDialog 默认按钮（2）、AstPieChart+AstRadarChart 空态「暂无数据」直写（应 `empty.default`）、AstForm DateRule、AstSelect「已选 N 项」。**说明 Ruling-1 豁免已开始侵蚀首批成果的完整性**——同类语义两套口径。

## 2. 像素/度量风险（与 workspace 规范红线的真实相交点）

### 2.1 三类风险（勘案定位）

- **R1 生产布局与文本度量耦合（正确性问题，非测试问题）**：AstAlarmPanel 3 处 `stringWidth("确认"/"未确认 "+n/"无报警")` 直接参与布局（ackWidth()/badgeRect()/空态居中）。换 locale 后若取值口径不一致（一处 key 化一处仍直写），按钮宽与文字错位。修复原则唯一：**布局计算与绘制必须引用同一 key 取值**（同源则任何语言天然一致）。
- **R2 selfCheck 逐字文案断言在非 zh locale 下假失败**：既有先例 AstPagination selfCheck 逐字断言「共 100 条」（P1-E spec §4 明示「包值必须保形」）。若未来 run-checks 在非默认 locale 环境跑、或某组件 selfCheck 切 locale 后未恢复（ParetoChart 已有「切回 zh」恢复先例，但**无强制纪律**），后续组件断言连锁假失败。
- **R3 默认文案驱动的宽度/几何断言**：**真暴露仅 AstButton**——其生产默认 loading 文案「加载中」随 locale 变化，而 selfCheck 逐字断言该默认值。**不受影响类（夹具文本显式传入，已逐条核）**：AstLoading 卡宽断言（`fsS.showLoading("加载中")` 显式传入，度量与断言同源）、AstTabs 指示条宽（「标签一」为测试自设标签）、Sankey「甲/丁」像素探针、Checkbox/Radio「选项」expW、Steps 标签容断言。判据一句话：**断言所用文本是否测试自备——自备者与 locale 无关，读组件默认文案者暴露**。
- **guidelines §文本规则的有利面**：省略号截断 + tooltip 兜底已是强规范（文本空间不足时禁止硬裁剪）——英文更长导致省略变多时，机制已有，只需断言口径不锚死「中文 N 字不省略」。

### 2.2 缓解方案（三件套，随迁移批次落地）

- **M1 locale 现场纪律**：凡 selfCheck 内调用 `setLocale` 的，必须 try/finally 切回（复用 AstAlert「主题现场应恢复」同款范式）；组件默认文案断言前显式 `setLocale(zh)` 固定现场。列入 guidelines selfCheck 检查单的一行。
- **M2 断言与文案解耦（值源头单一化）**：逐字断言改为与 `AstMessages.get(key)` 取值比较（如 AstPagination），改包值措辞时断言不碎。
- **M3 宽度断言保持相对口径**：几何契约断言本就以「文本度量 + padding」入式（guidelines §221），维持此口径即可；禁止新增「绝对 px + 固定中文串」双锚点断言。

## 3. 技术方案对比

| 维度 | A：扩展 AstMessages 单例（现状延伸） | B：直用 ResourceBundle 标准 SPI（去封装） | C：key 常量表 + 可替换 Messages 接口 |
|---|---|---|---|
| 零依赖红线 | 满足（JDK 内置） | 满足 | 满足 |
| Java 8 / UTF-8 | 已解决（自定义 Control） | 每个使用点自理（JDK8 默认 ISO-8859-1 必乱码） | 继承 A 的实现 |
| 改动量 | 零（基建在位） | 负改造（拆掉已验证封装） | 新增接口 + 全部调用点改注入/静态门面 |
| 防错性 | 三级回落永不抛、IAE 前置 | MissingResourceException 裸抛给绘制路径 | 同 A；常量表另防 magic-string 漂移 |
| 业务可注入文案 | 弱（BUNDLE_BASE 固定，业务无法换包） | 强（自带 ClassLoader/Control 自由度） | 强（换接口实现即可整包覆写） |
| 与 P1-E 兼容 | 33 处既有调用原样 | 不兼容 | 兼容（默认实现委托 AstMessages） |

**推荐：A 为主干**——基建已生效、自检完备、18 键真实运行，B 是负改造，C 的「可替换」当前无真实需求方（桌面单机、无二开文案覆写场景落地）。吸收 C 的一个件：**键位 completeness 自检**（V2 遗留项兑现：逐包键位集合与基础包一致断言 + AstMessages.KEYS 数组随批扩充），成本 0.5 人日。key 直串写法维持 P1-E 先例（33 处已如此），常量表仅在键数破 150 后复议。业务多语言扩展缺口（换语言包）如实记为 V2 候补：`registerBundle(locale, bundle)` 类 API，出现真实需求再立项。

## 4. 迁移策略（分批增量，与 Ruling-1 的处置）

- **批 1（MES 高频 chrome：操作路径上的按钮/弹层/状态/校验反馈，50 处 / 11 文件 / 约 34 新键）**：AstTableCore（10）、AstTable（1）、AstUpload（12）、AstWizard（5）、AstAlarmPanel（10，**含 R1 三处同源化修复**）、AstDialog（2）、AstMessageBox（2）、AstButton（2）、AstSelect（3）、AstForm（1）、AstDynamicForm（2）——处数逐组件对齐 §1.3，加总 50/11 自洽。AstEmpty 无直写文案，仅随批复核键语义，不计入处数。
- **批 2（日期时间族 + 图表术语 + 收尾，64 处 / 17 文件 / 约 44 新键）**：AstDatePicker（12）、AstCalendar（8）、AstTimePicker（4）、AstCalendarHeatmap（4）、AstTransfer（3）、AstCascader（1）、AstScanField（1）、AstDescriptions（4）、AstControlChart（4）、AstBoxPlotChart（5）、AstCandlestickChart（5）、AstWaterfallChart（3）、AstPieChart（3）、AstRadarChart（3）、AstScatterChart（1）、AstWaferMap（1）、AstParetoChart（2）——加总 64/17 自洽。
- **两批合计 = 114 处 / 28 文件（50+64、11+17），与 §1.3 总数逐位一致**；键数（34+44=78 新键）为 distinct key 估算，含共用假设：星期表头 7 键由 Calendar/DatePicker/CalendarHeatmap 三组件共用、「确定」复用 messagebox.button.ok、「暂无数据」复用 empty.default、「合计」AstTable 与 AstWaterfallChart 共用同一 summary 键。
- **Ruling-1 处置：废止豁免，改为「新组件文案一律 key 化」**。理由：①基建与先例已在位，单点成本已降为 `get(key)` 一行 + 包值两行，豁免的省事前提消失；②豁免三个月产出 114 处存量 + §1.4 的一致性债务，即为反证；③合同级双语硬需求不因豁免消失，债务只是后移并计息。过渡口径：存量按批 1/2 迁移，新代码即刻 key 化（selfCheck 断言文案、assertContrast 标签、异常消息、demo/bench 数据**不在**此列，维持直写）。
- **不迁移**：demo/ 演示数据（业务数据语义）、三件 bench 架（开发者工具）、`java -ea` 断言文案、内部异常消息（ParseException 等无 UI 出口者）。

## 5. 工作量与风险

**人日粗估**（单点成本：简单串 ~15 分钟〔定位+键名+包值两行+断言复核〕，参数化串 ~30 分钟）：

| 项 | 规模 | 估算 |
|---|---|---|
| 批 1 | 50 处 / 11 文件 / ~34 键（§4，基准 §1.3） | 2–3 人日（含 selfCheck 调整与 run-checks 重编号验证） |
| 批 2 | 64 处 / 17 文件 / ~44 键（§4，基准 §1.3） | 2–3 人日 |
| 键位 completeness 自检 + M1 纪律落 guidelines | — | 0.5 人日 |
| **合计（key 化主体）** | **114 处 / 28 文件 / ~78 新键（终态 ~96 键，含既有 18）** | **5–7 人日** |
| V2 已渲染组件自动刷新（LocaleChange 监听） | 另立项 | 3–5 人日（本报告不含） |

**翻译资产建议**：库**内置 en 默认包**（P1-E 先例：三包同仓、UTF-8 直写、键位一致强约束）——18 键英文已在包内，批 1/2 每键落 en 值，无外部翻译流水线依赖；MES 术语表随批沉淀（良率 yield / 判异 rule violation / 合计 total 等已在批 2 出现，防同词异译）。维护成本：新组件每文案 +1 key ×2 包值（边际 ~3 分钟）；键位 completeness 自检防三包漂移。风险清单：R1 同源化遗漏（批 1 内评审项）；R2 假失败（M1 纪律收口）；翻译质量（en 包由开发直写，非母语级——合同级交付前建议业务方校订一轮，记为交付检查项而非库阻塞项）。

## 6. 结论与建议

- **结论：做（有条件分批）。** 触发条件已满足——mes-roadmap 需求基线 §2.4 将「中英双语常为合同级硬需求」列入基线（「常为」= 以真实客户订单为准的倾向性判定，与本文「有条件分批」结论一致），且基建（P1-E）已生效并自检完备；剩余是**有界的 114 处 / 28 文件**，非「全量 88 文件」的模糊大锅（88 是当时含断言/注释的粗口径，本报告已收窄到真实 UI 面）。
- **建议节奏**：批 1（50 处 / 11 文件 / 2–3 人日）立即可排——它同时清偿 R1 布局耦合与 §1.4 残留两类既有缺陷，即使英文订单不来也独立成立；批 2（64 处 / 17 文件 / 2–3 人日）在英文客户订单落地或 roadmap P2 排期时启动；V2 自动刷新仅当出现「运行中切语言」真实场景再立项（当前 V1 语义「重启生效」对 MES 单机场景可接受）。
- **第一批可执行清单**（批 1 文件级，34 新键）：AstTableCore（5 键：筛选弹层 3〔确定复用 messagebox.button.ok〕+ 粘贴反馈 2）、AstUpload（11 键）、AstWizard（4 键）、AstAlarmPanel（5 键 + R1 修复）、AstDialog（0 键，复用 messagebox.button.*）、AstMessageBox（2 键：question.title + fallback.title）、AstButton（1 键）、AstSelect（2 键）、AstTable（1 键：summary.total）、AstForm（1 键：form.validation.date）、AstDynamicForm（2 键）→ 逐项加总 = 34 键，与 §4/§5 一致。
- **明确不做**：demo/bench/断言文案/内部异常的迁移；第三语言包；每组件 locale 上下文；运行中自动刷新（V2）；key 常量表（键数破 150 后复议）。
