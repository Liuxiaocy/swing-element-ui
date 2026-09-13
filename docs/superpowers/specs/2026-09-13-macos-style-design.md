# macOS 风格组件库改造设计（ElementMacTheme + 组件增强）

> 状态：设计评审中
> 日期：2026-09-13
> 前置：Phase A-E 引擎与基础设施已完成（动画时钟/playTo/spring/交叉淡化/快照弹层/goTo 迁移）
> 关联研究：四框架组件级专项研究（FlatLaf/Radiance/WebLaF/Material-UI-Swing，2026-09-13）

## 1. 已确认决策（用户裁定）

| # | 决策 | 结论 |
|---|---|---|
| D1 | 主题架构 | **新增 ElementMacTheme/Dark 成对主题**，可切换；现有 ElementLight/Dark 保留不动；组件经 `Theme.isMacStyle()` default 标记感知 mac 风格 |
| D2 | 字体 | **保持微软雅黑，只调排版**：基准字号 14→13（macOS 惯例）、小 11/大 15、标题 BOLD、组件内边距按 mac 密度 |
| D3 | 关闭交互 | **窗口级交通灯**（Dialog/Notification，新组件 MacTrafficLights）+ **组件级 × mac 化**（细线/圆形 hover 灰底，AstCloseButton 样式随 isMacStyle 切换） |
| D4 | 交付节奏 | **分批交付，每批 DocScreenshotGen 截图验收** |

## 2. macOS 设计规范

### 2.1 色彩（macOS 系统色）
- 语义色：systemBlue `#007AFF`、systemGreen `#34C759`、systemRed `#FF3B30`、systemOrange `#FF9500`、systemPurple `#AF52DE`、systemTeal `#30B0C7`。
- 中性色半透明体系：分隔线 `rgba(60,60,67,0.29)`、主文字 label `rgba(0,0,0,0.85)`、次级 0.55、三级 0.35（dark 对应白系）。
- 表面：窗口底 `#F5F5F7`（浅灰非纯白）、卡片/弹层白底 + `rgba(0,0,0,0.06)` 极浅描边；dark：窗口 `#1E1E1E`、面板 `#282828`、label 85% 白。
- hover/press 派生沿用 Phase C 公式（hover=20% 提亮、press=0.9 压暗），mac 半透明叠加色以 RGBA 直出。

### 2.2 形状与密度
- 组件高：Button/Input/Select 28px（紧凑）；圆角：按钮/输入 6px、卡片 10px、弹层 12px、Tag 胶囊 999。
- 按钮水平内边距 12px；输入框内边距 8px；弹层内容边距 12px（对齐 bug 修复批次建立的边距体系）。
- 描边 1px + 阴影沿用 PopupShadow（mac 更柔：加大模糊半径、降低不透明度）。

### 2.3 排版
- 雅黑保留；FONT_SMALL 11 / BASE 13 / LARGE 15（BOLD 用于标题）；行高随字号 +4。
- 数字/等宽场景（表格数值、时间）用 `Monospaced` 对齐可选。

### 2.4 图标（AstIcon 重绘）
- 全部 `draw*` 方法改 SF Symbols 风格：笔画 1.5-1.8px 等宽、`ROUND_CAP/ROUND_JOIN`、转折圆角化、网格 24×24 统一。
- API 不动（Type 枚举/尺寸/颜色参数不变），纯绘制层重绘，selfCheck 快照守护。

### 2.5 动效（复用现有引擎）
- 状态过渡统一 `Easing.spring`（临界阻尼）；时长分级：微交互 200ms、弹层 300ms、Dialog 350ms（mac 的"从容感"）。
- 弹层 scale 0.96→1 + fade 从宿主原点（已有能力，参数 mac 化）。
- 按钮按下 scale 0.97（新增 press 缩放）；hover 透明度/亮度过渡 150ms。

### 2.6 交互（关闭体系重构）
- `MacTrafficLights` 新组件：三圆点（红/黄/绿，直径 12px，间距 8px），非 hover 时灰点可配、hover 显语义符号（×/−/＋ 或 ▢）；回调 per 灯独立（red→关闭、yellow→折叠/稍后、green→确认/全屏，宿主自定义）。
- Dialog 标题栏、Notification 头部接入；`AstCloseButton` 在 isMacStyle 下细线化 + 圆形 hover 底。

## 3. 四框架借鉴要点（组件实现）

| 来源 | 借鉴点 | 用途 |
|---|---|---|
| FlatLaf | HiDPIUtils.paintAtScale1x（分数缩放 1x 绘制）、FlatArrowButton 通用箭头（圆角内偏移 1px 视觉居中）、焦点并入圆角几何模型、FlatSpinnerUI 的 mac stepper、FlatAnimatedLafChange 快照 | mac 主题直接参考：Spinner 改 mac 上下堆叠 stepper、箭头按钮抽通用类、主题切换截图动画已有 |
| Radiance | CommandButton 双区模型（动作区/次级区独立状态）+ Model-Presentation-Projection 三层、RichTooltip 富文本 tooltip（全局单例跟踪）、JSwitch selection-factor 拖动插值、表格条纹"绘制层统一画 + 渲染器只画内容"分层、TransitionLayout 子组件出入动画 | SplitButton/工具栏体系、富文本 tooltip、Switch 拖动、Table 斑马纹分层、列表项出入动效 |
| WebLaF | WebOverlay/WebProgressOverlay（任意组件加载遮罩）、日期"字段+面板+PopOver"三件套拆分、PopOver 方向碰撞翻转 + 窗口跟随、HotkeyManager WeakHashMap 注册、StyleRange 富文本标签、ComponentTransition | 加载遮罩、DatePicker 增强、Popover 增强、全局热键、富文本标签 |
| Material-UI-Swing | DropShadowBorder 预烘焙+切片缓存（我们已有 PopupShadow 同思路）、Slider 拖拽 halo 放大、RoundedCornerBorder 的 Area 圆角、SnackBar 的 9 宫格定位 + Timer 生命周期 | Slider 手感、圆角边角、SnackBar 定位参照（Notification 已实现同类） |

## 4. 新增组件目录（我们缺失、四框架有或 Element Plus 对齐缺口）

### 第一批（mac 主题配套 + 高通用性）
| 组件 | 来源参考 | 难度 |
|---|---|---|
| MacTrafficLights 交通灯 | macOS 原生 + FlatTitlePane 参考 | 低 |
| 三态复选框（TriState） | FlatLaf/Radiance 均有 | 低 |
| ProgressOverlay 任意组件加载遮罩 | WebLaF WebOverlay | 低 |
| CircularProgress 环形进度（确定/不确定） | Radiance | 低-中 |
| RichTooltip 富文本 tooltip（标题+多段+图标，全局跟踪） | Radiance | 中 |
| Switch 拖动交互增强（selection factor 插值） | Radiance JSwitch | 低 |

### 第二批（交互增强）
| 组件 | 来源参考 | 难度 |
|---|---|---|
| Segmented 分段控制器 | macOS NSSegmentedControl | 低-中 |
| SplitButton 分体按钮（动作区/菜单区） | Radiance CommandButton 双区模型 | 中 |
| 浮动 label 输入框（label 上浮动画） | Material 惯例（M-UI-S 未实现，做出差异化） | 中 |
| StyledLabel 富文本标签（StyleRange 区间样式） | WebLaF | 中 |
| CheckBoxTree（TreeCheckingModel 父子半选传播） | WebLaF | 中 |
| AutoComplete 自动完成输入 | Element Plus 对齐 | 中 |

### 第三批（Element Plus 对齐补齐，远期）
Skeleton 骨架屏、Result 结果页、Statistic 统计、Descriptions 描述列表、Image/ImageViewer 图片预览、Upload 上传、Anchor 锚点、Affix 固钉、Watermark 水印。

### 不做（显式排除）
Ribbon 全家桶（Office 式界面，工作量大且与 mac/Element 定位不符）、DocumentPane/DockablePane（IDE 式）、FileChooser/ColorChooser（JDK 自带可主题化后用）。

## 5. 表格组件重做（AstTable 2.0，用户专项）

**痛点根源**（已勘察）：现 AstTable 为 1963 行纯手写实现（自制 AstTableModel/HeaderView/BodyView/FooterView + sort/filter/expand/summary），未基于 JTable——键盘导航、单元格编辑、列宽拖拽、无障碍、标准选择行为全部缺失或手感不对，且维护成本极高。

**重做架构（四框架方式）**：**AstTable 2.0 = JTable 门面（composition）+ mac 绘制层**。
- 内部持真实 `JTable` + `TableRowSorter`（排序/过滤）、`DefaultTableColumnModel`（列宽拖拽）、标准编辑器体系（单元格编辑免费获得）；
- 公开 API 保持兼容（Column/setRows/setSort/setFilter/selection/expand/summary 等签名不变，语义映射到 JTable 体系；expand 行/summary 聚合行为自研保留）；
- 绘制按 Radiance 分层：斑马纹/行 hover/选中高亮在表 UI 绘制层统一画，渲染器只画内容；mac 风格：无竖网格线、1px 水平分隔线（半透明）、行高 28、选中 = 全行 accent 淡底、圆角选区；
- 表头自绘：macOS 风格表头（无边框、底部 1px 分隔、排序指示 chevron、可拖列宽）；
- 键盘导航（方向键/Tab/Home/End/PgUp/PgDn）、Ctrl/Shift 多选、双击编辑、右键菜单钩子——JTable 原生提供。

**分期**：作为独立 track 与 mac 主题批 2 并行（表格不依赖主题先行）；2.0 落地后旧实现删除。

## 6. 分批实施计划

| 批 | 内容 | 验收 |
|---|---|---|
| 批 1 | ElementMacTheme/Dark（色彩/形状/排版 token + isMacStyle）+ 注册 + Demo 切换 | 截图对比；BenchRunner theme.switch 首次出数 |
| 批 2 | 核心组件 mac 化：Button/Input/Select/Dialog/Notification + MacTrafficLights + AstCloseButton mac 化；AstTable 2.0（JTable 门面重做，独立 track 并行） | 截图对比 + selfCheck |
| 批 3 | AstIcon SF Symbols 重绘 + 第一批新组件（交通灯外 5 项） | 截图 + selfCheck |
| 批 4 | 第二批新组件 + 动效参数调优 + 全量组件截图验收 | 全量截图 + 76+ 自检 |

## 7. 明确不做
- 字体嵌入（Inter/SF）：D2 已裁定排版优先。
- Ribbon/DockablePane/DocumentPane/FileChooser：定位不符或可复用 JDK。
- 涟漪效果：Material 语义，与 mac 语言不符（mac 用亮度/尺寸反馈）。
