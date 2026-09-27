# Demo 属性缺口全量补齐实施计划（4 批次串行，87 项）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** 4 组审计出的「值得演示但未演示」属性全部补进 showcase（~87 项/45 组件），并修复 AstTableDemo 悬空引用（ComponentShowcase.java:2456）。

**Architecture:** 全部改动落在 `src/org/swelement/demo/ComponentShowcase.java` 单文件——并行不安全，4 批次**串行**（每批一个实现者、一提交、build+--selfcheck 收口）；批内项目均为既有 demo 单元的增强（加开关/行/交互回显），注册表 84 项计数不变。

**Tech Stack:** Java 8；零生产代码改动、零新文件、门禁脚本不动。

**审计依据:** 4 组并行审计结论（控制器会话持有；逐项清单随批次简报下发）。

## Global Constraints

- 仅 ComponentShowcase.java 一个文件；零生产代码改动（组件 API 不可用时报 BLOCKED，禁止改生产代码适配 demo）。
- **API 真实性红线**：每个新演示调用必须与组件真实 public 签名一致（写之前读该组件源码；审查者将逐项对照）。
- MES 语义样本；中文文案直写；匿名内部类风格；沿用 vstack/caption/row/lbl/fixed/interactionArea 助手与既有开关接线范式（AstSwitch + ItemListener 统一读 isSelected()）。
- 回调回显一律用 interactionArea（既有 4 处范式）——监听器演示必须界面可见，禁止 System.out。
- 每批收尾：`cmd //c build.bat` → 0 + `java -ea -cp out org.swelement.demo.ComponentShowcase --selfcheck` → `registry entries=84 … 全部构建成功`。
- 每批一提交（信息见各批）；既有断言零回退（--selfcheck 输出与上批逐字一致除新增外）。

## 批次清单

### 批次①: AstTable 页重构（13 项 + 悬空引用修复）
列头筛选 setFilter/clearFilter、合计行 setSummary、合并 setSpan、行状态 setRowStatus、空态 setEmptyComponent、多选 SelectionMode.MULTIPLE、冻结列 Fixed、分组表头 children、导出 toTsv/copyTsv/exportCsv、脏行 commit/discardDirtyRows、粘贴 setPasteListener、行展开 setRowExpandText、列编辑器 editor；删除「完整能力见 AstTableDemo」悬空行。
提交 `feat(demo): 表格页能力全量重构——筛选/合计/合并/冻结/导出/粘贴/编辑（demo 补齐 1/4）`

### 批次②: 输入/表单组（~20 项）
Input：setSuggestions+setShowSuggestionsOnFocus/maxLength/suffixIcon/prefix+suffixComponent；InputNumber setValueListener；FloatField setError/clearError/setLeadingIcon/禁用；TextArea setInvalid；Select Option 分组；Cascader setMultiple+setSelectionListener；DatePicker setRangeMode；TimePicker setRangeMode+setTimeRange+setTimeChangeListener；Calendar setDateListener；Switch addItemListener；Slider addChangeListener；Rate setValueListener；Transfer setChangeListener；Form setLabelPosition/reset/MaxLength+Regex+Type 规则；DynamicForm FieldSpec.regex。
提交 `feat(demo): 输入表单组属性补齐——区间/建议/监听回显/校验规则（demo 补齐 2/4）`

### 批次③: 数据/反馈组（~15 项）
Empty setImage；Badge setType 四色；Tag setOnClosed+EFFECT_LIGHT；Card addHeaderAction；Carousel setAutoplay；Collapse setChangeListener；Timeline setCardEnabled+描述行+WARNING 型；Statistic attachSparkline；Avatar 图片构造+setBadgeCount/Dot；Message 自定义时长；Notification 四角 Position；Drawer LEFT/TOP/BOTTOM 方向；Loading FULLSCREEN；Progress setValue 动态推进；Upload setLimit+setAcceptFilter（激活超限回显分支）。
提交 `feat(demo): 数据反馈组属性补齐——角标/轮播/方向/动态进度（demo 补齐 3/4）`

### 批次④: 图表+导航/基础/布局（~26 项）
BarChart setHorizontal 开关；addReferenceLine（柱状页宿主）；setPalette；Gauge setValue+滑块；Tooltip 四向 attach+LIGHT Effect；Popover setTrigger(HOVER)+方位；Dropdown 方向构造重载；Button setIconPosition(ICON_RIGHT)+setLoadingText；CloseButton setOnClose+禁用；SplitButton setEnabled；Split setOrientation(VERTICAL)+setResizeWeight；Row VAlign 变体；Space v/vglue；Grid (columns,hGap,vGap) 构造；Steps setDirection(VERTICAL)+setStepStatus+next/prev 按钮。
提交 `feat(demo): 图表与导航布局组属性补齐——参考线/配色/方位/竖向变体（demo 补齐 4/4）`

## 验收标准

1. 4 批全绿（build+--selfcheck 84 项逐批）；悬空引用消除。
2. 审查 API 真实性矩阵零伪造（87 项逐一对照组件源码）。
3. 既有 141 项门禁零回退（收口 run-checks）。
