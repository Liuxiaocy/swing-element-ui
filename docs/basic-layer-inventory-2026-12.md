# 基础组件层（`org.swelement.ui`）现状盘点与改造批次清单

- 盘点日期：2026-12-26
- 仓库/分支：swing-element-ui @ `trae/agent-77aba509ad289f95`（工作区干净，HEAD `02deca8`）
- 盘点方式：纯静态梳理（沙箱无 JDK / Maven）。未改任何源码、未动公共 API、未动 `docs/generated/*` 与 `docs/screenshots-baseline/*`
- 证据复现：所有数字来自仓库内文件（`docs/generated/components.json`、`run-checks.bat`、`src/**`、`test/**`、`tools/*.java`）的直接扫描，命令见文末附录

> 标注约定：**【事实】**＝有文件/行号证据；**【推断】**＝由结构信号推出、需 JDK 环境确认；**【待验证】**＝本环境无法执行。

---

## 1. 结论摘要

**【事实】**

1. 组件目录共 **140 条**（`ui` 116 / `composite` 24），`org.swelement.ui` 是最大的层：**126 个源文件 / 147,494 行**，占全部 `src` 的 **66.4%**（全库 259 文件 / 222,021 行）。
2. 演示分类里的「基础组件」是 **11 件**（`AstButton/AstIcon/AstStyledLabel/AstEllipsis/AstTag/AstDivider/AstCard/AstAvatar/AstAvatarGroup/AstBadge/AstContainer`），合计 **10,776 行（ui 的 7.3%）**，但扇入密度全库最高：`AstButton` 被 73 个文件引用（ui 32 / composite 16 / demo 13），`AstIcon` 51，`AstTag` 31，`AstCard` 29。
3. 结构性热点集中在 **9 个 ≥3000 行的巨型类**（含 2 个无独立文档的内部件）：`AstTableCore` 6751、`AstTable` 5950、`AstChart` 4409、`AstSelect` 3916、`AstDatePicker` 3608、`AstIcon` 3226、`AstUpload` 3157、`AstTree` 3028、`AstControlChart` 3002，合计 **37,047 行（ui 的 25.1%）**。
4. 文档与代码的可判定漂移共 **8 项**（§5），核心是「同一组件三套分类」（目录 `layer` / 演示 `category` / 文档侧边栏分组）、侧边栏漏挂 30 页、截图字段 95/116 为空、演示覆盖清单 `EXPECTED_COMPONENTS` 的范围与注释数字均已过期。
5. 可静态执行的 8 项门禁**全部通过**（含分层边界、产品代码零 `assert`、零控制台直写、i18n 键、版本一致、CatalogGen 四覆盖与 `--verify` 等价项、DocSnippetCheck 的 FQCN/链接/命令行类三小项）。
6. 依赖 JDK 的 8 类门禁（编译、140 条 selfCheck 实跑、546 段文档示例真编译、38 个 JUnit、token JSON 校验、视觉基线、截图生成、mcp-server 编译）本环境**无法执行**，因此不能声称「全绿」，只能声称「静态可判定部分无红灯」。

**【推断，需 JDK 环境确认】** 27 个组件零 `assertContrast`（其中 15 个是展示/交互件），与 AGENTS.md「每个组件的 selfCheck 必须包含所有状态的对比度断言」存在偏差；其中 6 个图表件可能由 `AstChart` 基类统一断言，6 个纯布局件可能属于规范豁免，需逐件跑 `java -ea` 核实。

---

## 2. 范围界定：「基础组件」的三套口径

**【事实】** 仓库里「基础组件」有三种落法，互相不等价，这是后续所有定位成本的来源：

| 口径 | 定义位置 | 规模 | 说明 |
|---|---|---|---|
| A. 分层口径（本报告采用） | `docs/superpowers/specs/component-design-guidelines.md` §2.1 表：`org.swelement.ui` → **基础组件**；`docs/generated/components.json` 的 `layer` 字段只有 `ui` / `composite` 两值 | **116 条**（`Layer=ui`） | 目录本身**没有 category 字段**，唯一机器可读分类轴就是 `layer` |
| B. 演示分类口径 | `src/org/swelement/demo/showcase/ShowcaseKit.java:202` `CAT_BASIC` → `messages.properties:332 demo.category.basic=基础组件` | **11 件** | `ComponentShowcase` 菜单里的「基础组件」页签 |
| C. 文档侧边栏口径 | `docs/sidebar.md` | 分组为 表单 23 / 数据展示 18 / 导航 9 / 反馈 12 / 图表 19 / 聚合业务件 19 / 其他 7 | **没有「基础组件」分组**，Button 归「表单」，Tag/Avatar/Card/Icon 归「数据展示」，Divider/Container 归「其他」 |

**范围裁定**：用户要求「以仓库组件目录中的分类为准」→ 取 **口径 A：`layer = ui` 的 116 条**为清单全集（其中 107 条已被演示分类收录，9 条只在目录：7 个布局件 + `AstRichTooltipManager` + 弃用别名 `AstScrollBarUI`）。同时把 **口径 B 的 11 件**作为「本层核心子集」单列并优先排序（§3.2、批次 B1），因为它们是扇入最高、改动成本最低的一批；若实际意图只是 11 件，则 B1 即完整交付，B2–B5 可延后。

**口径差异的代价（同一组件的三种归属）：**

| 组件 | 演示分类 | 文档页 | 侧边栏分组 |
|---|---|---|---|
| AstButton | 基础组件 | button.md | 表单 |
| AstIcon | 基础组件 | icon.md | 数据展示 |
| AstStyledLabel | 基础组件 | styledlabel.md | **未挂**（页面存在但导航不可达） |
| AstEllipsis | 基础组件 | ellipsis.md | **未挂** |
| AstTag | 基础组件 | tag.md | 数据展示 |
| AstDivider | 基础组件 | divider.md | 其他 |
| AstCard | 基础组件 | card.md | 数据展示 |
| AstAvatar | 基础组件 | avatar.md | 数据展示 |
| AstAvatarGroup | 基础组件 | avatargroup.md | 数据展示 |
| AstBadge | 基础组件 | badge.md | 数据展示 |
| AstContainer | 基础组件 | container.md | 其他 |

---

## 3. 组件清单

### 3.1 分层规模（`wc -l` 源码行）

| 包 | 文件数 | 行数 | 占 `src` | 目录收录 |
|---|---|---|---|---|
| `org.swelement.ui`（基础组件） | 126 | 147,494 | 66.4% | 116 |
| `org.swelement.composite`（聚合业务件） | 26 | 28,569 | 12.9% | 24 |
| `org.swelement.demo`（演示，不进产物） | 15 | 18,142 | 8.2% | — |
| `org.swelement.framework`（基类/工具） | 27 | 10,295 | 4.6% | — |
| `org.swelement.core`（主题/动画/弹层） | 29 | 9,754 | 4.4% | — |
| `org.swelement.chart`（图表算法） | 28 | 5,540 | 2.5% | — |
| `org.swelement.agent`（不进产物） | 8 | 2,227 | 1.0% | — |
| `test/java`（JUnit 数据层） | 40 | 6,350 | — | — |

`ui` 的 126 个文件构成：**122 个 `Ast*` 文件 + 4 个非 Ast 契约类**；目录 116 条 = 122 − 6 个 `CatalogGen.EXCLUDED`（`AstChart`、`AstTableCore`、`AstTableModel`、`AstTableBridgeModel`、`AstTableColumn`、弃用别名 `AstListPage`）。

**规模分布：** <300 行 15 件 / 300–600 行 23 件 / 600–1000 行 30 件 / 1000–2000 行 42 件 / 2000–3000 行 7 件 / ≥3000 行 **9 件**。中位数 928 行、P90 2,351 行——主体（72/126）集中在 600–2000 行，长尾是 9 个 ≥3000 行的巨型类。

### 3.2 核心子集：演示分类「基础组件」11 件

| 组件 | 行数 | 文档页（行数） | 截图 | 扇入（ui/comp/demo） | 对比度断言 | 键盘断言 | 硬编码色值 | 父类 |
|---|---|---|---|---|---|---|---|---|
| AstButton | 1823 | button.md (106) | 3 | 73（32/16/13） | 16 | 0 | 7 | AstInteractiveComponent |
| AstIcon | 3226 | icon.md (132) | 0 | 51（35/3/11） | **0** | 0 | 0 | AstDisplayComponent |
| AstStyledLabel | 875 | styledlabel.md (89) | 0 | 14（2/1/11） | 5 | 0 | 0 | AstDisplayComponent |
| AstEllipsis | 258 | ellipsis.md (38) | 0 | 3（1/0/2） | 1 | 0 | 0 | AstAbstractComponent |
| AstTag | 802 | tag.md (77) | 2 | 31（9/8/11） | 6 | 0 | **15** | AstDisplayComponent |
| AstDivider | 433 | divider.md (83) | 0 | 12（1/0/11） | 1 | 0 | 0 | AstDisplayComponent |
| AstCard | 977 | card.md (147) | 0 | 29（3/11/11） | 3 | 0 | 2 | AstDisplayComponent |
| AstAvatar | 721 | avatar.md (98) | 0 | 14（2/1/11） | 3 | 0 | 8 | AstDisplayComponent |
| AstAvatarGroup | 471 | avatargroup.md (51) | 0 | 13（1/0/11） | **0** | 0 | 0 | AstContainerComponent |
| AstBadge | 718 | badge.md (51) | 2 | 15（4/0/11） | 1 | 0 | 0 | AstDisplayComponent |
| AstContainer | 472 | container.md (104) | 0 | 12（1/0/11） | **0** | 0 | 0 | AstContainerComponent |
| **合计** | **10,776** | 11 页 / 956 行 | **7**（3 件） | — | 36 | 0 | 32 | — |

要点：【事实】11 件全部有文档页与自检入口；`AstIcon`/`AstAvatarGroup`/`AstContainer` 三件**零 `assertContrast`**（逐字核实 `grep -c assertContrast` 均为 0）；8 件无截图；`AstTag` 的 15 处色值是写死的 Element tint 三元组（`AstTag.java:105-109` 的 `LIGHT_BG`/`LIGHT_BORDER`/`DEEP_FG`），`AstAvatar.java:389-390` 预设色板重复了类型色原值（`0x409EFF`/`0x67C23A`/…）。

### 3.3 全量 `ui` 清单（按演示分类，括号内为源码行数）

- **基础组件（11）**：AstButton(1823) · AstIcon(3226) · AstStyledLabel(875) · AstEllipsis(258) · AstTag(802) · AstDivider(433) · AstCard(977) · AstAvatar(721) · AstAvatarGroup(471) · AstBadge(718) · AstContainer(472)
- **输入组件（23）**：AstInput(2090) · AstSearchInput(455) · AstTextArea(929) · AstFloatField(1142) · AstInputNumber(1375) · AstSelect(3916) · AstAutoComplete(1226) · AstMentions(1167) · AstCheckbox(1055) · AstRadio(766) · AstTriStateCheckBox(753) · AstSwitch(1502) · AstSlider(1281) · AstRate(998) · AstDatePicker(3608) · AstTimePicker(2024) · AstCalendar(1304) · AstCascader(2511) · AstTreeSelect(2657) · AstTransfer(1316) · AstForm(2813) · AstScanField(477) · AstDynamicForm(1055)
- **数据展示（15）**：AstTable(5950) · AstCollapse(958) · AstCarousel(1226) · AstTimeline(1460) · AstTree(3028) · AstProgress(916) · AstCircularProgress(808) · AstDescriptions(1286) · AstUpload(3157) · AstListPage(21) · AstBarcode(632) · AstQrCode(1511) · AstImage(976) · AstStatistic(582) · AstMarkdown(1722)
- **反馈（17）**：AstResult(443) · AstAlert(820) · AstMessage(999) · AstNotification(1439) · AstMessageBox(546) · AstDialog(1829) · AstDrawer(1114) · AstLoading(1206) · AstSkeleton(1319) · AstProgressOverlay(684) · AstPopover(1030) · AstPopconfirm(679) · AstTooltip(1083) · AstRichTooltip(438) · AstAlarmPanel(1427) · AstTypewriter(1043) · AstModelStatus(1137)
- **导航（13）**：AstMenu(2562) · AstTabs(1763) · AstAffix(255) · AstAnchor(476) · AstBreadcrumb(719) · AstPageHeader(541) · AstPagination(907) · AstDropdown(1184) · AstSplitButton(820) · AstSteps(1733) · AstSegmented(1271) · AstContextMenu(772) · AstWizard(927)
- **其他（9）**：AstEmpty(447) · AstTour(857) · AstWatermark(632) · AstFloatButton(446) · AstBacktop(292) · AstCommandPalette(500) · AstColorPicker(808) · AstCloseButton(506) · AstChatList(1659)
- **图表（20）**：AstBarChart(1188) · AstLineChart(1904) · AstPieChart(1027) · AstScatterChart(1616) · AstRadarChart(812) · AstBoxPlotChart(563) · AstCandlestickChart(594) · AstWaterfallChart(612) · AstFunnel(602) · AstBulletChart(430) · AstGauge(781) · AstHeatmap(1028) · AstCalendarHeatmap(1010) · AstSankey(1219) · AstTreemap(1021) · AstSparkline(496) · AstControlChart(3002) · AstParetoChart(851) · AstWaferMap(1381) · AstGantt(2351)
- **未被演示分类收录的 18 个文件**：AstChart(4409) · AstColumn(177) · AstGrid(436) · AstPanel(91) · AstRichTooltipManager(263) · AstRow(222) · AstScrollBarUI(59) · AstSection(241) · AstSpace(72) · AstSplit(493) · AstTableBridgeModel(496) · AstTableColumn(301) · AstTableCore(6751) · AstTableModel(1865) · DynamicFormSchema(259) · FormInvalidMarker(22) · FormValueProvider(29) · TableCellConverter(78)

---

## 4. 模块边界与相互调用关系

### 4.1 包边界（门禁实证）

**【事实】** 分层引用扫描（复刻 `tools/LayerBoundaryCheck.java`，按产品代码段截断、去注释/字符串、行内 token 匹配）结果：**零违规**。五点值得记录：

1. 允许方向 `ui → core / chart / framework` 被严格遵守；`ui` 源码**零** `org.swelement.composite`、零 `demo`、零 `agent` 引用。
2. 规范 §2.1 登记的 5 条存量例外**仍全部在用**（`framework/util/AstBindings.java`→`ui`、`framework/BenchRunner.java`、`MemoryProbe.java`、`UiLargeBench.java`、`ui/AstListPage.java`→`composite`），因此门禁的 stale 检查不会报红——但也意味着这 5 条短期无法清零。
3. `framework` 是 `ui` 的真正底座：126 个文件里 **104 个**落在 4 个框架基类 + 图表基类之下——`AstDisplayComponent` 33、`AstAbstractComponent` 23、`AstContainerComponent` 19、`AstInteractiveComponent` 19、`AstChart` 10（直接子类）。图表族本身是**两岔**：10 个经 `AstChart`（Bar/Line/Pie/Scatter/Radar/BoxPlot/Candlestick/Waterfall/Control/Pareto），10 个直接挂 `AstDisplayComponent`（Funnel/Gauge/BulletChart/Heatmap/CalendarHeatmap/Sankey/Treemap/Sparkline/WaferMap/Gantt）。
4. 无 `extends` 的 17 个文件 = 支撑类/契约类 + 弃用别名，是「公共 API 面」与「内部实现面」的实际分界线。
5. `ui` 层内 599 条类间引用（含 javadoc 提及，仅作强度参考），存在明确 hub（§4.3）。

### 4.2 继承骨架

```
core（主题/动画/弹层）
  └─ framework
       ├─ AstAbstractComponent（23 直接子类，abstract selfCheck()，默认 AccessibleRole.PANEL）
       │    ├─ AstDisplayComponent（33；含 AstChart 自身与 10 个图表件的直接父类）
       │    ├─ AstContainerComponent（19）
       │    └─ AstInteractiveComponent（19）
       └─ 图表基类 AstChart（4409 行，AstDisplayComponent 子类，10 个直接子类）
            └─ chart 包数据/算法（Scales、SpcStatistics、Candle…）
```

【推断】只要 `AstAbstractComponent` / `AstDisplayComponent` / `AstChart` 三个基类改动，影响面就是 `ui` 的 104/126 文件；这三处的任何行为调整都应按「全库级改动」走视觉评审与全量门禁，而不是按单个组件的改动对待。

### 4.3 扇入排行（被多少个文件引用）

| 排名 | 组件 | 扇入 | ui | composite | demo | 备注 |
|---|---|---|---|---|---|---|
| 1 | AstButton | 73 | 32 | 16 | 13 | 全库第一，跨层耦合最重的构件 |
| 2 | AstChart | 57 | 42 | 1 | 11 | 图表族基类，无独立文档 |
| 3 | AstIcon | 51 | 35 | 3 | 11 | 3226 行，图标绘制 hub |
| 4 | AstInput | 42 | 24 | 3 | 11 | |
| 5 | AstSelect | 41 | 19 | 5 | 12 | 3916 行 |
| 6 | AstInputNumber | 37 | 23 | 2 | 11 | |
| 7 | AstTable | 36 | 9 | 7 | 11 | 5950 行 |
| 8 | AstForm | 31 | 15 | 3 | 11 | |
| 9 | AstTag | 31 | 9 | 8 | 11 | 基础组件子集内第 3 |
| 10 | AstCard | 29 | 3 | 11 | 11 | composite 依赖最重的展示件 |

### 4.4 `ui` 内部强依赖边（引用次数）

| 依赖方 → 被依赖方 | 次数 | 含义 |
|---|---|---|
| AstTable → AstTableColumn | 318 | 表格列模型是表格主类的第一依赖 |
| AstTableCore → AstTableColumn | 172 | 同上，核心渲染与列模型高度耦合 |
| AstTableCore → AstTableModel | 149 | |
| AstForm → AstInput | 89 | 表单族以输入件为单元 |
| AstTable → AstTableModel | 87 | |
| AstAutoComplete → AstInput | 61 | 输入件嵌套复用 |
| AstTreeSelect → AstTree | 56 | 下拉树复用树件 |
| AstSelect → AstTag | 52 | 多选 tag 渲染耦合 |
| AstChatList → AstTypewriter | 49 | AI 组件族内部复用 |
| AstTableCore → AstTable | 46 | **双向依赖**：核心与主类互引，拆分时的首要断点 |

【推断】`AstTableCore ↔ AstTable` 是 `ui` 层唯一的双向强耦合对（46/34 次互引），也是「触碰即拆」的第一优先对象；`AstSelect → AstTag`（52 次）说明 Tag 的任何视觉改动会直接改到 Select 的多选外观。

### 4.5 结构性风险点

1. **入口形态不统一**【事实】：`ui` 中 119 个类声明 `void selfCheck(...)`、121 个类带 `main`；但 `AstScanField`（`AstScanField.java:255`）与 `AstDynamicForm`（`AstDynamicForm.java:631`）把断言**直接写在 `main`**里，没有 `selfCheck` 覆盖。`run-checks.py --discover` 因此识别不到它们（只扫 `static void selfCheck(`），目前靠 `run-checks.bat` 手工登记两条才没漏跑。
2. **无实例 `selfCheck` 的 7 个文件**【事实】：`AstTableCore`（有 `static` 自检，形态特殊）、`AstTableColumn`、`TableCellConverter`、`DynamicFormSchema`、`FormValueProvider`、`FormInvalidMarker`、`AstListPage`(别名)——前 4 个是有逻辑的支撑类，目前没有组件级自检覆盖。
3. **文档盲区**【事实】：`AstChart`（4409 行、扇入 57）与 `AstTableCore`（6751 行）被 `CatalogGen.EXCLUDED` 排除，无独立文档页；规格由各图表页与 `table.md` 间接覆盖，但 6751 行的核心渲染类没有入口文档。
4. **弃用面** 【事实】：71 处 `@Deprecated` 分布在 28 个类（`AstTag` 10、`AstDivider` 9、`AstScrollBarUI` 7、`AstButton` 5…），是下一主版本的删除债务。

---

## 5. 文档与代码漂移点

| 编号 | 漂移 | 证据 | 影响 | 级别 |
|---|---|---|---|---|
| D1 | 「基础组件」三套分类互不一致，且目录**无 category 字段** | §2 表；`components.json` 条目只有 `name/fqcn/layer/doc/selfCheck/screenshots` | 定位一个组件要先判三套口径；新人/AI 检索成本高 | 高 |
| D2 | 文档页 137 个，侧边栏只挂 107 个，**30 页导航不可达** | `docs/sidebar.md` vs `docs/components/*.md`；缺口含 `styledlabel.md`、`ellipsis.md`（基础组件内） | 页面存在但用户找不到；`DocSnippetCheck` 不检查导航可达性，门禁不会红 | 高 |
| D3 | 截图字段 95/116 为空（全库 21/140 有截图） | `components.json.screenshots` 复算一致，说明是**真实缺图**而非目录过期 | 文档视觉信息薄；`docs/screenshots` 目录里只有 21 个组件的前缀图 | 中 |
| D4 | 演示覆盖清单 `EXPECTED_COMPONENTS` 范围与注释数字双过期 | `ComponentShowcase.java:252` `MIN_REGISTRY=101`、`:254` 注释「105 项 = 85 widget + 20 图表」，实际数组 **106** 项；清单缺 `AstColorPicker`、`AstCommandPalette`（均为独立注册条目）与 7 个布局件；注册表实际 **139** 条 Entry | 自检只断言「≥ 清单且清单逐项存在」，漏项不会红 → 覆盖度声明失真 | 中 |
| D5 | `AstChart`/`AstTableCore` 无独立文档但被大量继承/引用 | `CatalogGen.EXCLUDED` 注释；扇入 57 / 19 | 巨型基类无规格入口，改动缺少文档锚点 | 中 |
| D6 | 自检入口形态不统一（2 件写在 `main`） | `AstScanField.java:255`、`AstDynamicForm.java:631` | `--discover` 动态发现漏掉，靠手工登记 | 中 |
| D7 | 文档厚度不均 | 中位 106 行；5 页 <40 行（`space.md` 33、`richtooltipmanager.md`、`ellipsis.md` 38、`panel.md`、`richtooltip.md`） | 薄页多为布局/内部件，示例深度不足 | 低 |
| D8 | 一页承载多组件：`crudpage.md` 同时是 `AstCrudPage`/`AstFilterBar`/`AstListPage` 的文档 | `CatalogGen.DOC_ALIAS` 3 条 | 侧边栏只指向 CrudPage，FilterBar 的 API 变更无处感知 | 低 |

**已核对为「无漂移」的项**（避免误报）：目录类清单/文档路径/截图字段与源码、`docs/screenshots` 三方逐条一致；137 个文档页全部被目录引用（零孤立页）；文档内相对链接与 `java -cp out` 命令行类全部存在；中英语言包 3189 键完全对齐；`AstMessages` 4200 处字面量键全部有定义；pom/README/CHANGELOG 版本一致（1.16.0）。

---

## 6. 当前校验状态

### 6.1 静态可执行项（已复刻并通过）

| 门禁 | 结果 | 关键数字 |
|---|---|---|
| CatalogGen 四覆盖（文档页 + selfCheck 入 bat 清单） | **PASS** | 140 条收录，0 ERROR |
| CatalogGen `--verify` 等价项（类清单/文档路径/截图字段） | **PASS** | 0 处差异 |
| LayerBoundaryCheck（依赖方向/场景后缀/零 setAccessible） | **PASS** | 0 违规；5 条例外均在使用 |
| RuntimeAssertCheck（产品代码零 `assert`） | **PASS** | 0 处 |
| LogDirectWriteCheck（产品代码零 `System.out/err`） | **PASS** | 0 处；`AstLog.StderrSink` 豁免点存在 |
| I18nKeyCheck（`AstMessages.get/getFmt` 字面量键） | **PASS** | 查 4200 处，0 缺失 |
| VersionCheck（pom/README/CHANGELOG） | **PASS** | 1.16.0 / 1.16.0 / 1.16.0 |
| DocSnippetCheck 静态三小项（摘录型 FQCN / 命令行类 / 相对链接） | **PASS** | 623 个 java 块（语句型 546 / 摘录型 77），0 漂移 |
| `run-checks.py --discover`（selfCheck 漏登记） | **PASS** | 83 个 static selfCheck 类，bat 221 类，0 未入清单 |

### 6.2 无法执行项（本环境无 JDK / Maven，结论未知）

1. `javac` 全量编译（259 个源文件，`-source/-target 8`）与编译告警；
2. **229 条** bat 自检实跑（含 140 条组件 `selfCheck`），以及 `-ea` 下的断言真伪；
3. `DocSnippetCheck` 的 **546 段语句型示例真编译**（文档 API 漂移的主判据）；
4. **38 个 JUnit** 测试（数据层；`test/java` 共 40 个源文件，含 2 个探针）；
5. `CatalogGen --verify` 的 `tokens-light/dark.json` 部分（需运行主题代码）；
6. `VisualBaselineCheck` 的 22 项像素基线（刻意不在主链，本机跨版本工具）；
7. `DocScreenshotGen` 截图生成/刷新；
8. `mcp-server` 编译与 McpServer 项。

**因此本报告只能给出「可静态判定的 8 项无红灯」；「全量门禁全绿」在本环境不可证。**

### 6.3 复刻方法与误差边界

静态复刻了 `tools/SourceScan.java`（注释/字面量剥离、产品代码分界、嵌套自检体跳过）、`CatalogGen`（EXCLUDED/DOC_ALIAS/BAT_ALIAS/截图字段）、`LayerBoundaryCheck`、`RuntimeAssertCheck`、`LogDirectWriteCheck`、`I18nKeyCheck`、`VersionCheck`、`DocSnippetCheck` 的第 2/3/4 项。误差来源：① `javac` 才能发现的类型/签名漂移不在覆盖内；② 我按文件名枚举而非 class 文件，若存在同名嵌套类偏差 ±1；③ 文档块分类依赖正则近似（与 Java 版同构，但边界样本未逐一对照）。凡与 Java 版结论可能不同的项，已归入 §6.2 或 §8 待验证。

---

## 7. 可执行改造批次清单

优先级依据规范 §1.1 的质量顺序（正确性/线程安全 > 可访问性 > 内容完整 > 视觉一致 > 性能），并结合「扇入 × 改动成本 × 回归风险」排序。每批都保持 **零第三方依赖、Java 8 字节码、不改公共 API**。

| 批次 | 范围 | 优先级依据 | 验收标准 | 回滚方式 |
|---|---|---|---|---|
| **B0 口径与导航治理**（零产品代码） | ① `docs/sidebar.md` 补挂 30 页（含 `styledlabel.md`/`ellipsis.md`）；② 新增三口径映射表（目录 layer ↔ 演示 category ↔ 文档分组）；③ 修正 `ComponentShowcase` 注释与 `EXPECTED_COMPONENTS` 范围（补 `AstColorPicker`/`AstCommandPalette`/布局族，或把断言改为与目录 `layer=ui` 等值） | 零风险、成本最低；直接消除 D1/D2/D4 三项高/中级漂移；为 B1–B5 提供唯一定位依据 | 侧边栏 137/137 覆盖；`DocSnippetCheck` 链接项绿；`CatalogGen --verify` 不变；`ComponentShowcase --selfcheck` 绿 | 文档与 demo 单文件回退 |
| **B1 基础组件 11 件质量基线**（演示分类「基础组件」） | ① `AstIcon`/`AstAvatarGroup`/`AstContainer` 补全状态对比度断言；② 8 件补截图（走 `DocScreenshotGen`，不手改生成物）；③ `AstTag` 15 处 tint 硬编码、`AstAvatar` 8 处预设色下沉主题 token（缺 token 先补 token）；④ 两件文档挂导航 | 10,776 行仅占 ui 7.3%，但扇入最高（Button 73/Icon 51/Tag 31/Card 29）；对比度属质量第 2 位；单件自检秒级可回归 | 三件 `selfCheck` 含默认/hover/active/disabled 断言且 `java -ea` 绿；截图入库后重跑 `CatalogGen`（工具生成）；`AstTag` 像素差异经 `VisualBaselineCheck` 同机对照确认 | 按组件一提交，逐件 `git revert` |
| **B2 令牌纪律收敛**（全 ui，57 处 / 15 类） | 产品代码段 `new Color(0x…)` 全部改走 `theme()/ElementTheme` token；`AstColorPicker` 调色板等「产品语义色」在规范登记例外 | 规范 §4.1 与设计理念 4「禁止脱离 token 的即兴色值」；token 单源是双主题（明/暗）正确性前提；属视觉一致性（第 4 位）但与 B1 共用回归窗口 | 产品段硬编码色值计数归零（例外表内除外）；明暗双主题渲染烟雾；`VisualBaselineCheck` 同机比对通过或差异备案 | 按类分批，一类一提交；基线不同步更新即可回退 |
| **B3 巨型类「触碰即拆」**（9 件 / 37,047 行 / ui 25.1%） | 顺序：`AstTableCore`(6751) → `AstChart`(4409) → `AstTable`(5950) → `AstSelect`(3916) → `AstDatePicker`(3608) → `AstIcon`(3226) → `AstUpload`(3157) → `AstTree`(3028) → `AstControlChart`(3002)；**纯内部重构，公共 API 与可见性不变** | 规范「触碰即拆」硬约束；`AstTableCore ↔ AstTable` 互引 46/34 次是唯一双向强耦合；单文件体积使任何改动都需全库回归，是维护成本主项。风险最高，故排在有 JUnit 数据层兜底之后 | 拆分前后 `java -ea` 自检输出逐字节一致；`api.diff.baseline` 不升、公共签名零变化；包内可见性不外扩；`run-checks` 全量绿 | 每类独立分支；先合「纯搬移」提交，再合「结构调整」提交 |
| **B4 自检与无障碍基线**（27 件零对比度断言） | 先 15 件非图表非布局（`AstIcon`/`AstAvatarGroup`/`AstContainer`/`AstMentions`/`AstSearchInput`/`AstSkeleton`/`AstImage`/`AstQrCode`/`AstBarcode`/`AstWatermark`/`AstTour`/`AstAffix`/`AstAnchor`/`AstBacktop`/`AstFloatButton`）；6 个图表件确认是否由 `AstChart` 基类覆盖；6 个布局件在规范登记「纯布局免文字对比度」豁免 | AGENTS 硬要求「每个组件 selfCheck 必须含所有状态对比度断言」；当前 27/114 未命中，属质量第 2 位缺口；键盘断言仅 14 件，需按交互件清单补齐 | 每件含全部状态断言；豁免项落入规范 §3.5 例外表；`run-checks` 全量绿 | 逐件一提交 |
| **B5 入口统一与 API 债务登记**（低风险，登记为主） | ① `AstScanField`/`AstDynamicForm` 断言收敛进 `selfCheck` 覆写（`main` 保留薄委托）；② 71 处 `@Deprecated` / 28 类整理成「下一主版本删除清单」；③ `ui.AstListPage` 薄别名删除窗口 | 一致性与可维护性收益明确但不紧迫；删除涉及主版本节奏，本批只登记不执行 | `run-checks.py --discover` 能发现全部自检类（无需 bat 手工补登）；删除清单入 `docs/decision-log.md` | 纯文档/薄委托改动，单独回退 |

**批次依赖与并行约束：** B0 → B1 →（B2 与 B4 可并行）→ B3；B3 与 B2 **不可并行**（都会改像素基线，互相污染视觉评审结论）。B3 的前置是「Table/Chart 相关 JUnit 数据层覆盖」，否则拆分缺乏回归护栏。

---

## 8. 待裁定与未验证项

**需要用户/团队裁定：**

1. 范围口径确认：以 `layer=ui`（116 条，本报告）还是演示分类「基础组件」（11 件，B1）作为本层交付边界？两者是本报告的「全集 / 核心子集」关系，B1 可按 11 件单独验收。
2. 是否允许为「同一组件三套分类」在 `docs/generated/components.json` 增补 `category` 字段（需改 `tools/CatalogGen.java` 并重生成——属生成物工具改动，需先记 `docs/decision-log.md`）。
3. 视觉基线更新窗口：B1/B2 的色值下沉必然造成像素差异，需要确定「同机 `VisualBaselineCheck` 对照 + 人工视觉评审」的窗口与责任人。
4. B3 拆分是否允许新增包内类（只新增包私有类、不改公共 API）——这决定拆分粒度。

**未验证（需 JDK 环境）：**

1. 27 件零 `assertContrast` 中，6 个图表件是否已由 `AstChart` 基类覆盖、6 个布局件是否属规范豁免（需逐件跑 `java -ea` 看断言路径）。
2. 57 处硬编码色值是否全部属「可下沉」，还是部分属 `AstColorPicker` 类产品语义色（需逐处判断）。
3. 14 个类使用 `javax.swing.Timer`（`AstPopover` 为 hover 延时、`AstMenu`/`AstSelect` 为关闭/滚动定时），是否违反规范 §4.4「动画走 Animator」——抽样看**不是**违规，但未逐件判定。
4. 546 段语句型文档示例的真编译结果、140 条 selfCheck 的实际断言强度、38 个 JUnit 的当前红绿。

---

## 附录：证据复现命令

```bash
# 目录与分类
python3 -c "import json;d=json.load(open('docs/generated/components.json'));print(d['count'],len(d['components']))"
grep -n "CAT_BASIC\|demo.category.basic" src/org/swelement/demo/showcase/ShowcaseKit.java src/org/swelement/resources/messages.properties

# 规模
find src/org/swelement/ui -name "*.java" | xargs wc -l | tail -1

# 演示覆盖清单
grep -n "MIN_REGISTRY\|EXPECTED_COMPONENTS" src/org/swelement/demo/ComponentShowcase.java

# 自检缺口
grep -L "void selfCheck" src/org/swelement/ui/*.java

# 对比度断言缺口（示例）
grep -c assertContrast src/org/swelement/ui/AstIcon.java

# 文档导航缺口
grep -o "components/[a-z]*\.md" docs/sidebar.md | sort -u | wc -l

# 静态门禁复刻（本报告使用的脚本，位于沙箱 /tmp/survey，非交付物）
python3 /tmp/survey/gates.py
python3 /tmp/survey/inventory.py
python3 /tmp/survey/drift.py
python3 /tmp/survey/metrics2.py
```
