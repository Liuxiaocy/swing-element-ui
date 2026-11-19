# 长尾 Wave 18：清偿波（登记缺陷与债务清零） 设计

- **日期**：2026-11-19
- **状态**：已批准（范围裁定=方案 B 四大登记项+minors 全扫；分解七任务经用户确认；三项裁定随本 spec 落定）
- **来源**：W12-W17 六波过程中登记在案的缺陷/债务 + W18 核实普查（2026-11-19，26 条登记全部仍有效或在档 + 新增发现 9 条）
- **分支**：`feat/w18-cleanup`（自 main@5707d84）
- **性质**：**无新 API**——缺陷清偿与债务清零波（AA 违规 19 处/工具 2 件/真 bug 1 组/钉补强与措辞 ~24 项）

## 0. 统一模式（横向纪律）

| 模式 | 先例 | 要点 |
|---|---|---|
| AA 清偿墨色替换 | AstHandoverLog 终修先例（:245/:568 textRegular+双主题 assertContrast 钉） | 违规处 textSecondary→getTextRegular()（light #606266=6.11 / dark 9.99 均过）；钉挂各文件**既有双主题烟雾循环**内（7 文件均已有），断言 `assertContrast(ink, overlaySurface, 4.5f)` 双主题；清偿注释随行（「textSecondary 在 light 卡面 3.08 不达 AA 禁用」纪律） |
| offline 再生回归口径 | W17-T7 全量再生先例 | 再生后 diff **只落在泄漏修复处**；按普查分布表核对（components 98 泄漏行为主修面，deep-dive 22 行随 regeneration 同步收敛，tutorial/community 本零泄漏不得新增） |
| 呈现守卫 | AstRecordList :422-428 现成范本 | `notifyUser` 类呈现路径 isShowing 守卫（未入窗静默跳过+System.err 留痕），**守卫必须不吞主流程状态收尾**（onFailure 的 setLoading(false) 恢复必达） |
| 钉补强 | W13-T1/W16 终审 M-1 等先例 | 新钉一律验证行为非实现；变异落盘纪律照常（AssertionError 原文+md5 与 green 互异） |

## 1. 任务分组（7 个）

### T1 composite 域 AA 清偿（最高规则项——19 代码点/7 文件 + N1 死三元）

| 文件 | 代码点（普查锚点 @5707d84） |
|---|---|
| AstScheduleBoard（6） | :218 summaryLabel / :570 headCell 列头 / :598 行负载标签 / :627 空槽占位 **fallback 分支**（主路径 textPlaceholder 不动）/ :646 DONE 单号 / :658 descL **死三元清理**（两支同色） |
| AstToolLifeView（3） | :230 summaryLabel / :561 REPLACED 刀编码 / :594 infoLabel |
| AstChecklistCard（3） | :188 uncheckedLabel / :513 headLabel / :556 appendSecondary 实现（服务 2 视觉行） |
| AstIqcCard（3） | :188 untestedLabel / :566 headLabel / :600 appendSecondary 实现 |
| AstAndonBoard（2） | :161 summaryLabel / :475 infoLabel |
| AstApprovalView（1） | :411 意见输入行 label |
| AstRecordList（1） | :994 逐行 description |

统一口径：全部→getTextRegular()（HandoverLog 先例；淡化语义处如 REPLACED/DONE 单号的视觉层级靠 textRegular 承担，javadoc 注明取舍）；每文件双主题钉挂既有烟雾循环；**合法保留三处勿动**（AstFormList :288 hintInk/AstDeviceMonitorView :403+:409 已有派生防护）。

### T2 offline 生成器（跨行强调归并 + ~~ 支持 + 再生回归）

- generate-offline.py：逐行处理无跨行拼接为泄漏机制——加**段内跨行归并预处理**（`**...**`/反引号对跨行先归并再逐行转）+ `~~...~~`→`<del>` 支持。
- 全量再生 offline.html；回归口径=diff 只落在泄漏修复处（普查实测：字面 `**` 97 个/≈48 对 + `~~` 14 个/7 处 + 反引号 25 个，源头 98 泄漏行；deep-dive 22 行随再生收敛；tutorial/community 本零泄漏不得新增）。
- 既有 2 存量幽灵（addEventListener 页面 JS/setOn 长名截断）不在范围勿混入。

### T3 owner-null 呈现守卫（真 bug——骨架滞留修复）

- 抛点：AstNotification :220（notifyUser 全局门面回退→activeWindow null→IAE）。
- **加重后果**：AstCrudPage onFailure 中 notifyLoadError 抛 IAE 跳过 :631 setLoading(false) → 加载骨架永久滞留+原异常掩盖。
- 修三处同构点（普查锚点）：AstCrudPage :630-632 / AstMasterDetailView :424-429 / AstWorkOrderReportPage :817-824——照 AstRecordList :422-428 范本 isShowing 守卫+System.err 留痕；**守卫不吞主流程收尾**（setLoading(false) 必达）；钉：未入窗组件触发失败路→无异常+loading 正确退出+System.err 留痕。
- javadoc 行为声明（未入窗静默跳过呈现，回调照发）；AstMessage/AstNotification 全局门面本体不在本波（登记长尾）。

### T4 DocSnippetCheck 扫描根增补（tutorial + community，方案 A：FQCN-only）

- 现状：扫描根无 docs/tutorial（16 篇/72 块/48 java 块，直扫真编译预计初始红 25-30）与 docs/community（N4 新发现，offline 收录但不扫）。
- 方案 A：比照 docs/framework 域仅 **FQCN 存在性校验**（出现的 AstXxx 类名在 src 真实存在，近零成本零初始红预期——现存漂移即扫即修）；真编译升级挂长尾。
- offline 收录/扫描覆盖不对称（N5）为备忘知悉项不动。

### T5 钉补强批次（G6+G7+G8+G9，~9 项）

| 项 | 锚点 | 动作 |
|---|---|---|
| T5-1 setFilterValues SELECT/DATE/Number 路径钉+部分失败语义 javadoc | AstCrudPage ≈:500-545 | 钉补强+javadoc 补句 |
| T5-2 回夹/作废不触发 onLoaded 双钉 | AstCrudPage 回夹路径 | 钉补强 |
| T5-3 loadingCard 硬编码 vgap 24→theme().getSpaceMd() | AstScheduleBoard ≈:231 | 小代码修（对齐 CrudPage 同款） |
| T5-4 「在档规范引用」身份断言两件 | AstChecklistCard ≈:482/AstIqcCard ≈:1313 | 钉补强（名称串→实例/身份） |
| T5-5 loadResults「值 null 跳过」钉 | AstChecklistCard ≈:323 | 钉补强 |
| T5-6 addRecord 渲染内容钉（末项渲染断言） | AstApprovalView ≈:88 | 钉补强 |
| T5-7 setReadOnly 幂等钉两处 | AstChecklistCard/AstIqcCard | 钉补强（一行断言级） |
| T5-8 removePage「当前页在被摘组节点子树深处」钉 | AstShellPage subtreeContainsId ≈:1188 | 钉补强 |
| T5-9 disabled 墨色钉双主题化+updateReport 列 3-5 断言 | AstToolLifeView/AstWorkOrderReportPage | 钉补强（案 A：补双主题） |

### T6 注释与 docs 措辞批次（G5+G10，~12 微项）

- javadoc 补句：MasterDetailView setOnSelectionChanged 窄表述+updateMasterRow 排序理由（T1-1/T1-2，masterview.md :115 联动）/CrudPage setRowActions z 序申报/DescCard commitEdit 第三种编辑器分歧注记。
- 注释清理：RecordList wrapRow 孤儿 javadoc/SectionCard removeTab 基线留痕注/TraceabilityView 重复 import/WorkOrderReportPage removeReport 重复词/BomExplorerView clickRow 两参版注。
- docs 措辞：spcanalysispage.md :84「见下节」改指名节引用/masterview.md V1 边界句更新（「V1 为内存全量；V2-3 起增 loader 双模式，仍无分页通道」）。
- **T4-1 裁定落地**：RecordList 行点击按键口径 javadoc 写死现状（任意按键算行点击——过滤属行为变化不值）。

### T7 交付面

- CHANGELOG [未发布] 新段：①墨色可见变化声明（composite 域 19 处浅色次级文字加深至 AA 达标——视觉变化清单）/③行为修复声明（未入窗失败呈现静默跳过+骨架滞留修复）/工具变化（DocSnippetCheck 扫描根+offline 泄漏收敛）/钉补强与措辞批次概括。
- offline 再生已随 T2；本任务核对全量门禁+台账清零确认（26 登记+9 新增逐条对账）。

## 2. 不做（登记长尾）

ui 域 textSecondary ≈25 处/15 文件（N9——多为画布文字落面各异，另立波）；placeholder token 全局口径（N3——ScheduleBoard :627 主路径 1.75:1 装饰字形，超本波范围）；tutorial 真编译升级（④ 方案 A 后续）；AstMessage/AstNotification 全局门面 owner-null 本体改造（N7 后续——本波只修三消费点）；T2-5 wireTable 幂等早退（裁定非缺陷不处理）；T2-6 行操作覆盖尾列（技术债在档）；行操作迁移候选（AstTable 原生操作列出现后）。

## 3. 三项裁定（随本 spec 落定）

1. **T2-5（wireTable setLoading(false) 幂等早退跳过 revalidate/repaint）不处理**——普查评估非缺陷（真实 frame 全绿无回归）。
2. **T4-1（RecordList 行点击按键口径）javadoc 写死现状**——任意鼠标按键算行点击；过滤右键属行为变化，不值当。
3. **T6-1（wireViolationClick 防御分支留痕）已够不动**——:376 现有注释已留痕。

## 4. 兼容性

**可见变化两笔（CHANGELOG 声明）**：①composite 域 19 处浅色次级文字加深（textSecondary→textRegular，AA 达标——视觉层级靠字重/尺寸保持，淡化语义处取舍 javadoc 注明）；③未入窗失败呈现静默跳过+骨架滞留修复（行为修复）。工具两笔：DocSnippetCheck 扫描根扩大（FQCN-only）/offline.html 泄漏收敛再生。零 API 变化。
