# 批次 E1：导出族/getters/键盘可达性/事件族 + 1.14.0 发布（Wave 11）设计

- **日期**：2026-11-14
- **状态**：已批准（范围裁定 E1 经用户选定；两节设计均经确认）
- **来源**：批次 E1 普查（2026-11-14，基于审计+src 现状逐条核对——59 条已交付/241 条剩余中取 E 字面+事件族 ≈35 条）
- **分支**：`feat/e-export-getters-kbd`（自 main@b476640）
- **性质**：收官波——机械批量+键盘交互+发布；**审计主线批次（A-E）至此全部交付**

## 1. 导出族 4 + getters ≈20

### 导出族（打印/报表嵌入免临时文件）

| 组件 | API | 设计 |
|---|---|---|
| AstBarcode | `BufferedImage toImage()`（可选 `toImage(int scale)`）+ `static boolean isEncodable(String)` | 复用 exportPng 绘制路径离屏渲染不落盘；isEncodable 包装包私有 encode 校验 |
| AstQrCode | `BufferedImage toImage()`（可选 scale）+ `static boolean canEncode(String)` | 同上；空内容/超容量 false 不抛 |

### getters（纯读回，纯新增无逻辑）

AstTimeline `getItems()/getItemCount()`；AstKpiBoard `getKpis()`；AstListPage 四槽 `getFilter()/getToolbar()/getTable()/getPagination()`+`getSelectedRows()`；AstMasterDetailView `getPagination()/getSelectedRowValues()`；AstCrudPage `getSelectedRowData()`；AstToolLifeView `getTools()/getToolsByStatus()`；AstWorkOrderReportPage `getReports()`；AstApprovalView `getRecords()`；AstScheduleBoard `findOrder(String)`；AstSlider `getMin()/getMax()`（step 若既有字段一并读口）；AstSplit `getFirstComponent()/getSecondComponent()`；AstSection `getTitle()/getDescription()`；AstGrid `getColumns()`；AstWaferMap `getCategoryCounts()/getYield()`。

钉：toImage 尺寸/内容非空+isEncodable 边界；getters 每件写入→读回一致。

## 2. 键盘可达性 7 + 事件族 4

### 键盘可达性

| 组件 | 修法 |
|---|---|
| AstCloseButton | `doClick()` 派发（覆写基类钩子——键盘 Space/Enter 激活即派发既有 fireClicked） |
| AstFloatButton | 同款+禁用判断 |
| AstBacktop | `backToTop()` 提公开（包私有 :158）+doClick 派发 |
| AstSelect | 公开 `showPopup()/hidePopup()/isPopupVisible()`（私有三口提公开）+闭合态键盘展开（Space/Enter/↓——键位装载从弹层开时扩到闭合态） |
| AstTreeSelect | 同款三口+键盘开合 |
| AstDropdown | 弹层键盘选择（↑↓/Enter/Esc——移植 AstContextMenu 同款实现） |

### 事件族（A5 弱引用多播——Wave6 纪律）

| 组件 | API |
|---|---|
| AstCarousel | `addChangeListener(BiConsumer<Integer,Integer>)`（old,new——五路切换统一汇入 goTo 通道后派发） |
| AstDropdown | `setItems(Item...)/addItem(Item)/removeItem(int)`+Item 禁用+`setItemEnabled(int,boolean)`（W10 ContextMenu/Collapse/Segmented 同款结构） |
| AstMentions | `setSubmitListener(Consumer<String>)`（Enter/Ctrl+Enter 提交） |

钉：键盘族 Robot 合成键（VK_SPACE/ENTER/上下）驱动断言+停泊纪律；事件族计数钉+越界 IOOBE。

## 3. 交付面 + 1.14.0 发布

- demo：键盘可达性集中演示页+各件并入；docs ≈15 篇；offline 全量扫描（Python 字节口径）；CHANGELOG [未发布] 条目
- **T4 发布 1.14.0**：五版本面齐（pom×3/SERVER_VERSION/README）+CHANGELOG 转正+门禁 1 轮+本地 annotated tag v1.14.0（1.12.0/1.13.0 先例；止于本地不 push——集成阶段推送）

## 4. 任务分组（4 个）

T1＝导出族+getters（机械批量）；T2＝键盘可达性 7；T3＝事件族 4+交付面；T4＝1.14.0 发布。

## 5. 不做

审计长尾 210 条（composite 域 71/图表轴控制 27 等——无用户指示不立项，普查清单在会话记录）；Candlestick/Scatter 点击回传 OHLC/xy 坐标增强（W6 等价交付判定的语义深化——留长尾）；v1.11.0 追溯 tag（开放项）。

## 6. 兼容性

纯新增 API；CloseButton/FloatButton/Backtop 键盘激活从「无响应」变「派发」与 Select/TreeSelect 闭合态展开均为审计定缺陷修复口径；无视觉变化。
