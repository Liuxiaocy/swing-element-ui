# 批次 D 余项：增量移除与 final 解封/运行时参数（Wave 10）设计

- **日期**：2026-11-14
- **状态**：已批准（两节设计均经用户确认）
- **来源**：审计 §五 批次 D 定义+各域条目（:95/:102/:401/:473/:529/:542/:802/:851-852/:1072/:1462；Tree/Transfer 已随 Wave7 交付）
- **分支**：`feat/d-runtime-mutations`（自 main@d409059）
- **性质**：新增单方法族——移除项三件+final 解封三件+运行时参数四件（10 组件约 25 API）

## 1. 移除项 trio（P1——现只能整体换组件）

| 组件 | 新 API | 设计 |
|---|---|---|
| AstContextMenu | `removeItem(int)`/`clear()`/`setItemEnabled(int,boolean)` | 内部项列表摘除+重弹层装配；clear 保留键盘/宿主挂接状态；越界 IOOBE |
| AstCollapse | `removeItem(int)`/`clearItems()` | 私有 items 与 UI 面板同步摘除；展开索引随位移重映射 |
| AstSegmented | `removeItem(int)`/`clearItems()`/`setItems(String...)` | 选中索引钳制（删选中项→钳剩余末位或 -1）；setItems=clear+批量 add |

## 2. final 解封三件（P1——现只能销毁重建）

| 组件 | 新 API | 设计 |
|---|---|---|
| AstImage | `setImage(Image)`/`setIcon(Icon)` | 换图重绘+首选尺寸重算+布局失效 |
| AstTag | `setType(Type)` | 运行时换色系；paint 走 token 派生零特判 |
| AstCard | `setTitle(String)` | 标题行更新；8+ 复合视图零改动（收益面非改动面） |

## 3. 运行时参数四件（P1×3+D 点名 P2×1）

| 组件 | 新 API | 设计 |
|---|---|---|
| AstGauge | `setRange(double min, double max)` | min≥max IAE；刻度缓存失效重建；值钳制到新量程 |
| AstDescriptions | `setColumns(int)` | 栅格重排（列数界校验） |
| AstGrid | `setColumns(int)` | 解封+重建栅格+子项重排（界校验） |
| AstCarousel | `setInterval(int)`/`setHeight(int)`/`setSlides(List)`+`addSlide(SlidePainter)`/`removeSlide(int)` | interval≤0 IAE+计时器重臂；height 尊重 getPreferredSize（行为修正——现忽略 setPreferredSize 系审计缺陷）；removeSlide 当前索引钳制；空列表空态 |

## 4. 不做（留批次 E 择优）

Carousel setLoop/arrowMode/indicatorVisible（P2）与 addChangeListener（P1 事件族——与 Dropdown P1 一起 triage）；AstDropdown 全部 P1（非 D 字面）；Segmented getItemText/setItemEnabled/setBlock（P2）；Descriptions addItem(span)/removeItem/getValue；Collapse insertItem/setOpenIndices；ContextMenu attachTo。

## 5. 交付面

demo 各件并入既有页一景（Tag 换型/Collapse 删分组/Gauge 量程/Carousel 间隔等）；docs 十篇（实际篇名为准）；offline 全量模式扫描（Python 字节精确口径——W9 复审教训）；CHANGELOG [未发布] 段 feat 条目（1.14.0 后续统一发）。

## 6. 任务分组（3 个）

T1＝移除项 trio+final 解封三件；T2＝运行时参数四件；T3＝交付面收口。

## 7. 兼容性

纯新增 API 零破坏；Image/Tag/Card final 解封与 Carousel 高度尊重均为审计定缺陷的修复口径；复合视图零改动。
