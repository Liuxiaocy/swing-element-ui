# 批次 A 收尾清理（Wave 4）设计

- **日期**：2026-11-11
- **状态**：已批准（含 ⑨ 文档豁免裁定）
- **来源**：Wave1-3 各终审台账累积 15 项（收官波）
- **分支**：`feat/a-cleanup-wave4`（自 main@717fc23）
- **性质**：迁移/微修/文档/基线——收官散件，无新设计

## 1. 范围与验收（15 项）

### A 迁移（2 项）

| # | 项 | 修法 | 验收 |
|---|---|---|---|
| A1 | demo 22 处弃用调用（7 文件）+ ShowcaseKit:266 示例串 | 逐处迁移至 add/removeXxxListener——**每处字段持有**（A5 弱引用纪律：匿名内部类直接传会被 GC 静默失效）；ShowcaseKit 串同步改写（教新 API+持纪律） | 全库 demo 零弃用 setter 调用；行为不回归（各 demo 页功能照旧） |
| A2 | docs/api:11 两处滞后（setScanListener 指引 + 「已有 setValueListener」） | 改 addScanListener / addValueListener 口径 | 与 Wave3 源码侧一致 |

### B 收口/性能（2 项）

| # | 项 | 修法 | 验收 |
|---|---|---|---|
| B1 | setColumnVisible 列收口（JDK columnRemoved 自 removeEditor 静默丢编辑） | 门面 setColumnVisible:1338 体首 `closeEditSession(true)`（列结构变更——与行收口同语义） | 编辑中隐藏列→提交落原行（钉）；Wave3 台账注记删除 |
| B2 | 派生循环 memo 化（Progress.barInk/Circular.arcInk/Slider.trackInk） | 派生结果缓存字段（主题/轨道变化失效——照 ensureContrastMemo 先例或实例字段+onThemeUpdated 失效）；自定义主题不可达时 ensureContrast 兜底 | paint 期零分配（代码审查级）；自检回归绿 |

### C 边角视觉（4 项 + 1 裁定）

| # | 项 | 修法 |
|---|---|---|
| C1 | Transfer 圆角边框注释「与输入家族一致」但未随族 | 边框改 controlBorder（随族） |
| C2 | Carousel 箭头圆盘描边（自述承载可见性）仍 borderBase | 改 controlBorder + 3f 断言 |
| C3 | AstForm 裸 JTextField 兜底边框 | 兜底路径同步 controlBorder（若该路径可达）或注释锚定不可达 |
| C4 | Table 合计行上缘分隔线（B1 同角色） | 改 headerSeparator 同款派生墨 |
| C5=⑨ | Button hover/active 边框对 hover 淡染底 2.86/2.60 | **裁定：文档登记豁免**——hover 底本身是对页底的装饰性淡染、边框对页面底恒 3.15 达标；§1.6 补邻外侧口径句 |

### D 规范/文档（3 项）

| # | 项 | 修法 |
|---|---|---|
| D1 | §1.6 按钮样式选中例外登记 | 豁免清单补一句（W3-T4 裁定保留——防未来评审误判） |
| D2 | CHANGELOG clickCountToStart 措辞收窄 | 「仅当编辑器改配为单击起编时（库默认双击、门面未暴露）」 |
| D3 | §1.6 邻外侧口径句（C5 配套） | 一句 |

### E 基线/nit（4 项）

| # | 项 | 修法 |
|---|---|---|
| E1 | 基线 18 张 PNG 随 C1-C4 视觉变化重生成 | `java -cp out tools.VisualBaselineCheck --refresh` |
| E2 | offline.html（776KB 含 setScanListener 旧文）重生成 | grep 确认无生成器——手工更新滞后段或记录为手工维护文档（以实际核查为准） |
| E3 | 复核 nit：M7 注释措辞（观测 2 判序误导）/circularprogress「弧段 primary」/Checkbox 选中端边框无钉 | 三处微修 |
| E4 | CHANGELOG Wave4 条目 + run-checks 全量收口 | — |

## 2. 任务分组（4 个）

T1＝A 迁移（纪律密集）；T2＝B 收口/性能；T3＝C 边角+D 规范文档；T4＝E 基线重生成+收口。

## 3. 兼容性

A/B/C 零公开 API 变化；B1 缺陷态修复；C 视觉微变（基线随更）；D/E 纯文档/工具。
