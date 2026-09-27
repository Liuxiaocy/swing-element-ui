# 间距慷慨化升级 设计裁定+实施计划（合并文档）

日期：2026-09-27
状态：生效中
来源：UI 设计师全库间距审计（4 组并行：基础/输入表单/数据反馈/布局导航图表）。「文字↔边框、文字↔组件、组件↔组件间距尽量大」。

## 1. 硬约束（红线）

- 控件高度档位不动（SizeTier 40/32/28；表头 44/36/32；各 ROW_H）——全部拔高均为横向/浮层/容器内边距，纵向不撑高。
- 间距值必须落 token（XS..XXL=4/8/16/24/32/48），本次顺带清魔法数。
- **断言同步规则**：被钉断言改为引用同一常量/token 表达式（公式化跟随），禁止删除或放宽方向；像素探针若已用常量/活算则自动跟随。
- 邻近法则不倒挂：组内 ≤ 组间 50%。

## 2. 变更裁定表（adopt）

### R1 「12 系」→ MD(16) 全库收编（文字↔边框主拔高）
Input HPAD{16,12,10}→统一 16；TextArea PAD_LEFT 12→16；FloatField PAD_X 12→16；
TimePicker/Cascader 触发框 12→16；Select/AutoComplete/Input 建议项行 12→16；
Segmented PAD_X 12→16；Tooltip/RichTooltip 水平内距 12/14→16；ContextMenu CELL_PAD_X
12→16（与表格族同步）；Dropdown 行内距 14→16+面板上下 6→8+分隔线内缩 12→16；
**Table 族 CELL_PAD_X 12→16（Table/TableCore/Descriptions 边框格/AlarmPanel TEXT_PAD 四文件同源联动）**；
SplitButton PAD_X 12→16；Empty/Alert/Timeline 卡/Carousel 箭头距 12→16；Message 内距字面 token 化至 16/8。

### R2 容器内边距 Element(16)→Group(24)
Card 内容区、Descriptions 容器、Statistic 容器、Notification 卡片、AlarmPanel 四周、
Upload 面板上下 8→16。Dialog/Drawer/ListPage 已在 24 档维持。

### R3 表单/布局拔高
AstForm 行距 Group(24)→XL(32)、按钮区上距 Group→Section(48)（层级 8≤32<48 ✓）；
AstGrid 行距 SM→MD(16)（行列等距，EP 惯例）；AstWizard 三区 0 gap→内容区上 MD(16)+
按钮区上 Group(24)；AstSection 头部↔内容 SM→MD；AstPanel 默认 FlowLayout 5→SM(8)。

### R4 弹层/图表统一
AstChart tooltip 内距统一 Element(16) 四边（清 8/16 混档）；Chart 标题↔下方 SM→MD(16)；
MessageBox BorderLayout(24,8) token 化（值不变）。

### R5 小 gap 上靠（图标↔文字、元素间 6/4→8）
Segmented ICON_GAP 4→8；FloatField ICON_GAP 6→8；Cascader CB_GAP 6→8；Rate 星距 6→8；
Transfer 勾选框距/搜索垫/按钮垫 10/6→16/8/16；InputNumber 步进 gap 4→8；Tag 文字↔关闭
4→8+CLOSE_RIGHT 6→8+SMALL VPAD 2→4；Pagination 按钮间 4→8；Progress 轨道↔文字 6→8；
Alert 标题↔描述 4→8；Button SMALL/DEFAULT HPAD 14/20→16/24、ICON_GAP SMALL 6→8；
Badge/Avatar 外扩 PAD 12→16（同步 Avatar 内嵌字面）；Stat label↔数值 0→8、数值↔sparkline 0→8；
Collapse 标题左缘 16→24；Statistic/Empty 图标↔文案→16、文案↔按钮→24；Loading spinner↔文字 22→24。

### R6 Tabs/维持清单
Tabs 横向标签内距 12→16、竖向左距 12→16（指示条宽公式 token 化值不变）。

**审查追认（补记）**：Tooltip/RichTooltip 纵向内距 6→8 / 10→16（浮层非档位高，追认生效）；Carousel 指示点距 12→8（token 化落档——点簇属组内元素，8=Inline 档为设计意图）；AstStatistic label↔数值与数值↔sparkline 各让 SM(8)（R5 原列项，S 批遗漏由审查快修补齐）。

**维持（明确不改）**：Row 默认 SM/Column 默认 MD（规范锁定）；AstChart 组件 pad Group(24)、
图例↔绘图区 Element(16)、轴刻度带 XS(4)、dataZoom 带 SM（图表惯例+断言面）；Menu 行内距
（已 16）；Breadcrumb 项距（合计已≈24+）；Dialog/Drawer/ListPage（已 24 档）；Split 1px 分隔线；
Section 标题↔说明 XS(4)（强耦合阅读单元）；Tag DEFAULT VPAD 4（防超按钮档高）；步骤条节拍
结构值。

## 3. 实施批次（单分支串行 3 批 + 整支审查）

### 批次 S1：输入/表单族（B 组）
R1 输入族各件 + R5 相关（Segmented/FloatField/Cascader/Rate/Transfer/InputNumber/Slider
trackInset 12→16）+ R3 全部（Form/Grid/Wizard/Section/Panel）。build.bat→0。
提交 `feat(spacing): 输入表单族间距慷慨化——内距 16 收编与表单行距拔高（S1/3）`

### 批次 S2：数据/反馈容器（C 组）
R1 Table 族四文件联动 + R2 容器拔高 + R5/其余（Empty/Alert/Message/Carousel/Progress/
Loading/Timeline/MessageBox token 化）。build.bat→0。
提交 `feat(spacing): 数据反馈容器间距慷慨化——CELL_PAD 16 与容器 24（S2/3）`

### 批次 S3：基础控件+导航+图表（A/D 组）
R1/R5 剩余（Button/SplitButton/Tag/Badge/Avatar/Tooltip/RichTooltip/Dropdown/ContextMenu）
+ R4 图表 tooltip/标题距 + R6 Tabs。run-checks.bat→FAILED=0。
提交 `feat(spacing): 基础控件与图表间距慷慨化——弹层统一 16 与标签内距（S3/3）`

## 4. 验收

1. 三批门禁全绿；被钉断言全部公式化同步（审查对照审计的断言影响清单逐一核）。
2. 无新增栅格外魔法数（审计 ⚠ 项全部收编或豁免注明）。
3. 纵向零变化红线：全部控件/行高断言原值通过。
4. demo --selfcheck 84 项构建成功。
