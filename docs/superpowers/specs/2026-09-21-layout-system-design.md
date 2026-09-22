# 布局体系设计（Layout System）：企业软件"开箱即用、无需二次调整"

日期：2026-09-21
状态：待评审
决策记录：布局原语采用**混合式**（Row/Column 权重原语 + AstGrid 定宽列栅格 + AstForm 多列）；不做 Element 式 24 列 span 栅格；本轮交付为设计 spec，实施分 P1/P2/P3 三批。评审增补（2026-09-21）：**Mac 主题确认退役**（§12，选项 A，任务 T10b 排在 T11 之前，CHANGELOG 记 breaking change）；Demo 收敛为单一 ComponentShowcase（§13，本轮后实施，本轮起新内容只进 showcase）。

---

## 1. 背景与问题

评审结论（2026-09-21，三路代码调查 + 既有文档核对）：

| 编号 | 问题 | 证据 |
|---|---|---|
| P0-1 | 页面级布局层缺失：全库唯一布局容器 AstContainer（4 槽 BorderLayout，尺寸 64/220/48 硬编码不可配）；无 Row/Col、无水平/垂直排列、无间距组件、无主从分栏 | `AstContainer.java:36-44`；全库 grep `AstRow\|AstCol\|AstGrid\|AstSpace\|AstStack` 零命中 |
| P0-2 | 间距体系断层：Theme 三层 token（尺码 4/8/16/24/32/48 + 语义 inline/element/group/section）已建立，但组件采用率 20/80（25%），基础控件层零采用；页面组装层完全没有消费面 | `Theme.java:282-376`；demo 49 页手写 101 处 GridBag 约束、105 处 VerticalStrut、98 处 EmptyBorder，间距魔法数字 4/6/8/10/12/14/15/16/20/24 混用 |
| P1-1 | 尺寸档位不统一：无公共 SizeTier；19 个组件各自定义 SIZE_* int 常量；4 个离群高度（SplitButton 默认 28、Pagination large 36、Segmented 24、Switch 26）；`Theme.getSize(String)` 为死代码 | `AstSplitButton.java:59`、`AstPagination.java:54`、`AstSegmented.java:53`、`AstSwitch.java:310`；getSize 无组件消费者 |
| P1-2 | 弹层/卡片内边距硬编码：Dialog/Drawer body 24、Card contentGap 12 等 115 处像素硬编码分布在 48 文件 | `AstDialog.java:267-312`、`AstDrawer.java:309-328`、`AstCard.java:65` |
| P2-1 | 图表 preferredSize 不自治：AstChart 固定 480×320，demo 必须手动双设 setSize+setPreferredSize | `AstChart.java:257`、`AstChartDemo.java:241-242` |
| P2-2 | AstForm 仅单列、标签宽固定 100、无按钮区约定 | `AstForm.java:211-214`（BoxLayout Y）、`:37` |

用户侧已自发产生布局抽象需求：10 个 demo 各自复制私有 `section()` 方法；ComponentShowcase 自造 `vstack()/row()/caption()`。本项目框架设计原则第 1 条即"约定优于配置：合理的默认值，常用功能开箱即用"（`2026-08-30-ui-framework-design.md` §1.3）——布局层是当前最大的未兑现项。

## 2. 目标与非目标

**目标**：组件组合上屏后无需二次调整大小、位置、内外边距——间距与结构全部来自库级约定，用户零参构造即得到规范正确的布局，且布局结果在任意窗口尺寸下几何可预测。

**非目标（明确不做）**：

- Element 式 24 列 `span` 百分比栅格——Web 流式布局遗产，桌面像素场景下与控件固定 preferred 宽度冲突；权重/FILL + 定宽列栅格的表达力覆盖全部企业高频场景。
- 响应式断点——`2026-09-16-principles-gap-analysis.md` 已裁定为远期条件任务；本设计以"弹性优先级"（显式 FILL 声明决定谁吃剩余空间）替代。
- RTL、第三方布局库依赖（MigLayout 等）——违反零依赖原则。
- 存量组件内边距像素级复刻 Element Web——只收敛到 4/8pt token 栅格。

## 3. 确定性四律（增补进 component-design-guidelines.md）

1. **间距唯一定义**：布局类 API 的 gap/spacing 参数只接受 `Space` 枚举，不接受任意像素。任何两屏的间距语言必然一致。
2. **尺寸唯一定义**：`SizeTier` 枚举与 `Theme.getControlHeight(SizeTier)` 是控件高度唯一来源；同档同行控件中心线必然对齐。
3. **默认值即推荐值**：布局组件零参构造 = 规范正确布局（Row 默认 gap=INLINE 且垂直居中；Column 默认 gap=ELEMENT 且水平靠左）。不写参数就是对的；写了参数也只有 6 档可选。
4. **preferredSize 契约**：布局原语永不压缩子组件低于其 preferredSize；拉伸只发生在显式 FILL 声明；Column 宽度默认取最宽子项。布局原语内部自行处理 maximumSize/alignmentX，用户不再接触 BoxLayout 陷阱。

## 4. 总体架构：四层

```
L3 页面模板    AstListPage / AstSplit / AstContainer 增强
L2 组合约定    AstGrid / AstForm 升级 / Dialog·Drawer·Card token 化
L1 布局原语    AstRow / AstColumn / AstSpace / AstSection / AstPanel（适配桥）
L0 token 层    Space 枚举 / SizeTier 枚举 / Theme.getControlHeight（既有间距 token）
```

依赖方向自上而下单向。L1/L2 为 P1 优先级，L3 与 L0 中的离群修复分 P2/P3（见 §10）。

## 5. L0：Space / SizeTier 枚举与 Theme 扩展

### 5.1 Space 枚举（新增 `org.swelement.core.theme.Space`）

```java
public enum Space {
    XS, SM, MD, LG, XL, XXL;          // 对应 Theme.getSpaceXs()..getSpaceXxl()
    /** 解析为当前主题像素值 */
    public int resolve(Theme t);
}
```

- 枚举序数与 token 档位一一对应；`resolve` 只委托 Theme 既有尺码层方法，不新增数值来源。
- 语义层（INLINE/ELEMENT/GROUP/SECTION）不进枚举：语义是组件**默认值**的选择（如 Row 默认 INLINE），由组件构造器表达，API 面只暴露 6 档尺码枚举——参数空间最小化。

### 5.2 SizeTier 枚举（新增 `org.swelement.core.theme.SizeTier`）

```java
public enum SizeTier {
    LARGE, DEFAULT, SMALL;            // 序数 0/1/2 与全部现有 SIZE_LARGE/DEFAULT/SMALL int 常量对齐
    public static SizeTier of(int legacyInt);   // 兼容旧 int API 的桥
}
```

### 5.3 Theme 接口扩展

```java
/** 控件高度唯一来源；默认 40/32/28 */
default int getControlHeight(SizeTier tier);
```

- 默认实现 40/32/28 全主题唯一，无任何主题覆写（Mac 主题已确认退役，§12；T1 到 T11 之间无人消费此方法，不存在过渡期双轨问题）。
- `AstButton.SIZE_HEIGHT`、`AstInput.SIZE_HEIGHT` 等 19 处私有数组迁移为读取此方法（P3 批次，见 §9.3）。
- **删除死代码 `int getSize(String key)`**：4 个主题实现 + ThemeManager 桩 + 相关 selfCheck 断言同步删除。全库无组件消费者，属未接线扩展点。

## 6. L1：布局原语（新增于 `org.swelement.ui`）

实现约束（四个组件共用）：继承 `AstContainerComponent`；自定义 LayoutManager（不使用 BoxLayout/FlowLayout，从根上规避对齐陷阱）；间距全部经 `Space.resolve(theme())`；主题切换时 revalidate。

### 6.1 AstRow — 水平排列

```java
public class AstRow extends AstContainerComponent {
    public enum VAlign { TOP, CENTER, BOTTOM }
    public static final boolean FILL = true;

    public AstRow();                          // gap = Space.INLINE(8)，垂直居中
    public AstRow(Space gap);
    public AstRow(Space gap, VAlign align);
    public Component add(Component c);        // 自然尺寸，按 preferredSize 排布
    public Component add(Component c, boolean fill);  // fill=true 吃剩余空间；多个 FILL 均分剩余
}
```

行为契约：preferredSize = 各子项 preferred 宽之和 + gap×(n-1)，高 = 最高子项；minimumSize 同 preferredSize（永不压缩子项）；子项垂直按 VAlign 对齐（默认 CENTER——同档控件等高时中心线必然共线）；无 FILL 时 Row 自身宽度=preferred，在有界父容器中被拉伸时多余空间留尾部（不分配）。

### 6.2 AstColumn — 垂直排列

```java
public class AstColumn extends AstContainerComponent {
    public static final boolean FILL_WIDTH = true;

    public AstColumn();                          // gap = Space.ELEMENT(16)
    public AstColumn(Space gap);
    public Component add(Component c);           // 水平靠左，宽度=各自 preferred，不被拉伸
    public Component add(Component c, boolean fillWidth);  // 宽度吃满 Column 实宽
}
```

行为契约：preferred 宽 = 最宽子项 preferred 宽；子项一律水平靠左且各自宽度不被拉伸（内部以子项 preferred 宽布置，杜绝 BoxLayout 的 X stretching）；父容器强拉 Column 宽时子项仍靠左不变形。这是对 demo 中 `setAlignmentX(LEFT)` + `setMaximumSize` 手工防御的库级替代。

### 6.3 AstSpace — 占位组件

```java
public final class AstSpace extends JComponent {
    public static AstSpace h(Space space);   // 水平占位：宽=token 值，高 0（不撑高所在 Row）
    public static AstSpace v(Space space);   // 垂直占位：高=token 值，宽 0（不撑宽所在 Column）
    public static AstSpace hglue();          // 水平弹性（宽随容器伸缩，高 0）
    public static AstSpace vglue();          // 垂直弹性（高随容器伸缩，宽 0）
}
```

token 化的 strut/glue 替代品，方向性语义与 `Box.createHorizontalStrut/createVerticalStrut` 一致：占位组件的零维保证它不参与交叉轴的 preferredSize 计算（正方形占位会撑高所在 Row，属设计错误，已排除）。

### 6.4 AstSection — 区块骨架（demo section() 的库化）

```java
public class AstSection extends AstContainerComponent {
    public AstSection(String title);              // 说明文字可省略
    public AstSection(String title, String description);
    public Component add(Component c);            // 内容区，纵向堆叠多个内容块（块间 ELEMENT）
}
```

行为契约：标题用排版预设 Subtitle、说明用 Body 弱化色；标题-说明间距 XS(4)，说明-内容间距 SM(8)，区块底部外间距 SECTION(48) 由外部（AstColumn gap 或页面）承担——Section 自身不带底部大间距，避免双层间距叠加。10 个 demo 的私有 `section()` 复制即此组件的需求实证。

### 6.5 AstPanel — 主题安全的通用面板（裸 Swing 组件的适配桥）

问题：布局原语的子槽接受任意 JComponent，但裸 Swing 组件（JPanel/JLabel/第三方）不跟随主题——Ast* 全家在基类即 `setOpaque(false)` 并注册 ThemeManager 监听（`AstAbstractComponent.java:38-40`），裸 JPanel 在暗色主题下显示为亮色块、主题切换后手动设置的背景失效。`AstContainer.setHeader` 对传入组件背景的防御性检查（`AstContainer.java:89-91`）与 demo 中大量手动 `setBackground` 即此缺口的存在性证明。

```java
public class AstPanel extends AstContainerComponent {
    public AstPanel();                         // 透明分组模式（默认）：不绘制自身背景，"主题安全的 JPanel"
    public AstPanel(LayoutManager lm);         // 指定布局管理器（无参默认 FlowLayout，与 JPanel 认知一致）
    public AstPanel(boolean bordered);         // 面板模式：绘制 paintContainer（fillBlank 底 + borderBase 边 + 主题圆角）
    public void setPadding(Space space);       // 四边内边距 EmptyBorder(token)，替代手写像素
}
```

- 透明模式零绘制（不覆写 paintComponent），仅提供主题监听、revalidate 与安全分组——把第三方或 JDK 组件包进 AstPanel 即获得正确的主题行为。仅作透传容器、不需要可见表面的裸组件也可不包直接用（背景由父级决定）。
- 面板模式复用基类既有 `paintContainer()`（`AstContainerComponent.java:95-107`），实现成本接近零；语义是"朴素无标题的 Card"——Card 带阴影/hover 语义，面板模式无，两者不合并。
- AstContainer.setHeader/setAside/setFooter 现有的背景防御检查**保留不动**（行为兼容）；传入 Ast\* 或 AstPanel 组件时天然正确，防御分支自然不再命中。

### 6.6 与裸 Swing 组件的双向适配契约（写入各布局原语 javadoc）

- **作为父容器**：AstRow/AstColumn/AstGrid/AstSection/AstPanel 的子槽接受任意 `java.awt.Component`，布局只依赖标准 `getPreferredSize`/`getMinimumSize` 契约，无 Ast\* 类型要求——JPanel、JScrollPane、第三方 Swing 组件均可直接放入，与放入 JDK 容器行为一致。
- **作为子组件**：布局原语自身是标准 JComponent，preferredSize 按 §6.1-6.4 契约计算，可放入任意既有 LayoutManager（BorderLayout/GridBagLayout/第三方表单引擎），几何表现可预测。
- **主题边界**：主题适配止于 Ast\* 组件自身；裸组件需要可见表面或独立分组时包一层 AstPanel（§6.5），这是官方适配桥，不要求改造第三方组件源码。

## 7. L2：结构栅格与组合升级

### 7.1 AstGrid — 定宽列栅格（表单/筛选区专用）

```java
public class AstGrid extends AstContainerComponent {
    public AstGrid(int columns);                 // 列距 ELEMENT(16)，行距 INLINE(8)，columns 1..8
    public AstGrid(int columns, Space hGap, Space vGap);
    public Component add(Component c);           // 行优先顺序填充
    public Component add(Component c, int span); // 跨列，1..columns
}
```

行为契约：**列等宽**（可用宽度均分给 columns 列，允许 ±1px 误差）；行高 = 该行子项最大 preferred 高；preferred 宽 = 各列自然需求宽之和 + 间距（无界预测量用），实际布局时**填满父容器宽度**（栅格是块级语义，与 Row 的"不拉伸"默认相反——这是有意差异：表单两列应均分表单宽，行内元素应保持自然宽；在 javadoc 中明示）。子项在其格内水平拉伸填满格宽（表单控件期望等宽），若需自然宽可外套 AstRow。span 超出剩余列时换行起排；columns×span 越界（span>columns）抛 IllegalArgumentException。

### 7.2 AstForm 升级（多列、自适应标签、按钮区）

新增 API（全部向后兼容，现有单列行为不变）：

```java
public void setColumns(int columns);         // 1..4，默认 1；内部字段区改用 AstGrid(columns) 排布
public void setLabelWidthAuto();             // 按最宽标签（含必填星号）测量，替代固定 100
public void setActions(Component... buttons);// 按钮区：左对齐、按钮间 INLINE(8)、与字段区间距 GROUP(24)
```

细则：

- columns>1 时字段行优先填充；字段区内部构造 `new AstGrid(columns, Space.ELEMENT, Space.GROUP)`——列间距 ELEMENT(16)，行间距沿用现有单列行为的 GROUP(24)（显式传参覆盖 Grid 默认行距 INLINE，保证 setColumns(1) 与旧版逐像素一致）；POS_TOP 标签模式下标签在格内顶部。
- `setLabelWidthAuto()` 在首次 validate/显示时测量（动态加字段后重新测量）；显式 `setLabelWidth` 优先级更高。
- `setActions` 生成独立按钮行，参与 validateForm 的错误清除语义；不与 addField 混排。
- AstForm 自身的 setSize(int)/setSize(SizeTier) 继续下发所有字段控件（既有行为）。

### 7.3 AstContainer 增强

```java
public void setHeaderHeight(int h);   // 默认 64，下限 40
public void setAsideWidth(int w);     // 默认 220，下限 160
public void setFooterHeight(int h);   // 默认 48，下限 32
```

越界参数抛 IllegalArgumentException；默认值与现状完全一致，零迁移成本。

### 7.4 AstDialog / AstDrawer / AstCard token 化（来源收敛，含两处微调级视觉变更）

| 位置 | 现值 | 改为 | 视觉变化 |
|---|---|---|---|
| AstDialog body 内边距 `AstDialog.java:295` | 24 | `getSpaceGroup()`（24） | 无 |
| AstDialog footer 布局 `:312` | (RIGHT,12,16) | (RIGHT, resolve(MD), resolve(LG)) | 按钮间 12→16；垂直 16→24 仅按钮换行时可见（footer 定高 64） |
| AstDrawer body 内边距 `AstDrawer.java:328` | 24 | `getSpaceGroup()` | 无 |
| AstCard DEFAULT_CONTENT_GAP `AstCard.java:65` | 12 | `getSpaceElement()`（16） | **12→16**（列入 §9.4 风险表） |
| 标题栏高 48 / footer 高 64 等结构尺寸 | 48/64 | 维持常量 | 无（结构尺寸不属间距 token 范畴） |

## 8. L3：企业页面模板

### 8.1 AstListPage — 列表页（筛选 + 表格 + 分页）

```java
public class AstListPage extends AstContainerComponent {
    public void setFilter(Component filter);     // 筛选区（建议传 AstGrid），与表格间距 GROUP(24)
    public void setToolbar(Component bar);       // 可选工具行（建议 AstRow），与表格间距 INLINE(8)
    public void setTable(Component table);       // 通常 AstTable；居中拉伸填满剩余空间
    public void setPagination(Component pager);  // 通常 AstPagination；右对齐，与表格间距 ELEMENT(16)
}
```

- 间距/背景全部内定（上表），用户只填四个槽；任一槽可省略。
- 分页联动便利方法（基于既有 API 的具体实现，无待定项）：

```java
/** 全量数据翻页样板：pager.setTotal(all.size()/pageSize)，翻页回调按页切片 table.setRows(...) */
public static void bind(AstTable table, AstPagination pager, List<Object[]> allRows, int pageSize);
```

  依赖的 AstPagination.addPageChangeListener(IntConsumer)/setTotal 与 AstTable.setRows 均为既有公开 API（`AstPagination.java:182/222`、`AstTable.java:448`）；页大小变化由调用方重调 bind 刷新。

### 8.2 AstSplit — 主题化主从分栏

```java
public AstSplit(Component first, Component second);  // 水平分栏，默认比例 0.3
public void setResizeWeight(double w);               // 0.0~1.0
```

基于 JSplitPane 定制：分割条 1px、色用 `getBorderBase()`、continuousLayout 默认开、关闭 oneTouch 扩展；首面板最小宽 160。垂直方向经 `setOrientation` 支持（沿用 JSplitPane 常量）。

## 9. L4：一致性治理

### 9.1 SizeTier 统一入口

- 19 个已有 `setSize(int)` 的组件全部增加 `setSize(SizeTier)` 重载（内部 `SizeTier.of(legacy)` 转发）；javadoc 标注枚举为推荐入口。旧 int 常量与旧方法**保留且不标 @Deprecated**（约 60+ 处 demo/库内调用，避免迁移噪音，遵循"改动时逐步"既定原则）。
- 新组件一律只提供枚举版。

### 9.2 离群高度修复（视觉行为变更，风险表 §9.4）

| 组件 | 现状 | 改为 | 影响 |
|---|---|---|---|
| AstSplitButton | {36,28,24}，默认 28 | {40,32,28}，默认 32 | 三档全变，默认档与 AstButton 对齐 |
| AstPagination | {36,32,28} | {40,32,28} | 仅 large 档 36→40 |
| AstSegmented | 固定 24 | 档位化 {40,32,28}，默认 32 | 高度 24→32，变化明显 |
| AstRadio | 固定 32 | 档位化（高度数组对齐 AstCheckbox 借用 getControlHeight 的做法） | 默认档不变 |
| AstSwitch | 固定 26 | **豁免**：行内轻控件，靠 Row 的 VAlign.CENTER 参与同行排版 | 无 |
| AstTag | 派生高 | **豁免**：同上 | 无 |
| AstSlider / AstBreadcrumb / AstSteps / AstDropdown(菜单行高) | 独立 | **豁免**：展示/导航/菜单密度与控件档位解耦，理由各自写入 javadoc | 无 |

档位补齐（新增 setSize(SizeTier)）：AstTextArea（行高×rows + 档位内边距）、AstSegmented、AstRadio；AstAutoComplete 为组合 AstInput 的包装（`AstAutoComplete.java:47`），setSize 直接委托内嵌 AstInput；AstFloatField 为自绘控件（非 AstInput 组合），按自身绘制逻辑实现档位高度数组 {40,32,28}。

### 9.3 存量魔法数 token 化（P3，分批）

- 批次：Drawer(11 处) → Select(10) → Transfer(8) → Dialog(7) → Collapse(6) → 其余零散。
- 归档规则：**就近取 token，等距时向上**（10→8，12→16，14→16，6→8）。
- 例外：非间距类结构尺寸（标题栏高、行高、图标尺寸）不 token 化，维持常量。
- 每批次的视觉差异由该组件 selfCheck 既有几何断言兜底，断言值随归档同步更新。

### 9.4 风险表（视觉行为变更全集）

| 变更 | 幅度 | 缓解 |
|---|---|---|
| SplitButton 三档高度 | 36/28/24 → 40/32/28 | demo 迁移 + selfCheck 更新；与 AstButton 对齐是评审认定的正确终态 |
| Pagination large 档 | 36 → 40 | 同上 |
| Segmented 高度 | 24 → 32 | demo 展示页更新 |
| Card 多内容块间距 | 12 → 16 | 轻微；DEFAULT_CONTENT_GAP 常量保留（值改为引用 token） |
| Dialog footer 按钮间距 | 12 → 16（垂直 16 → 24） | 微调；token 化来源收敛（§7.4），与 md/lg 档对齐，selfCheck 兜底 |
| 硬编码清理批次中的 10/12/14 归档 | ±2~4px | 分批小步提交，逐批 run-checks |
| AstChart preferredSize 自适应（§9.5） | 图表在容器内改为填满可用区 | 兜底 480×320 保证 pack 阶段不塌陷；AstRadarChart 原子类覆写 520×400 一并删除，无父兜底统一 480×320（P3 落地，取代早期雷达尺寸需求） |

### 9.5 AstChart preferredSize 自治（P3）

覆写 `getPreferredSize()`：父容器存在且宽度 > 0 时返回填充父容器可用区的尺寸（下限 240×160 兜底）；否则返回 480×320。目标：demo 与业务代码不再手动 `setSize()+setPreferredSize()` 双设；既有 demo 双设代码保留不冲突（显式设置优先于覆写计算）。

## 10. 任务划分（供 writing-plans 拆解；P1 → P2 → P3 顺序实施）

| 批次 | 任务 | 内容 | 验收 |
|---|---|---|---|
| P1 | T1 | Space/SizeTier 枚举 + Theme.getControlHeight + 删除 getSize(String) | 枚举 selfCheck：resolve 六档精确断言、getControlHeight 三档 {40,32,28} 断言 |
| P1 | T2 | AstRow / AstColumn / AstSpace | 几何断言：gap 精确像素、同行中心线共线（Δy=0）、Column 宽=最宽子项、无压缩断言（容器缩小时仍保持 preferred） |
| P1 | T2b | AstPanel（透明/面板双模式 + setPadding） | 断言：透明模式暗色主题下组件自身无背景绘制；面板模式背景=fillBlank、边=borderBase；padding=token 精确值 |
| P1 | T3 | AstSection | 断言：标题-说明-内容间距精确 token 值 |
| P1 | T4 | AstGrid | 断言：2 列均分差 ≤1px、span 跨列几何、行高=行内最大值、越界 span 抛 IAE |
| P1 | T5 | AstForm 升级（columns/labelWidthAuto/actions） | 断言：auto 标签宽=测量值、按钮区间距、两列下字段坐标 |
| P1 | T6 | Dialog/Drawer/Card token 化（§7.4 表） | 既有断言全部保持通过（Card gap 断言值 12→16 同步更新） |
| P1 | T7 | 确定性四律写入 component-design-guidelines.md | 文档评审 |
| P2 | T8 | AstListPage（含 §8.1 bind 分页联动） | 断言：四槽间距精确值；bind 翻页后 table 行数与切片一致 |
| P2 | T9 | AstSplit | 断言：分割条 1px、默认比例 0.3 |
| P2 | T10 | AstContainer 尺寸可配 + ComponentShowcase 新增"布局"分类页：AstRow/AstColumn/AstSpace/AstSection/AstPanel/AstGrid、AstForm 多列、AstListPage/AstSplit 及企业三页面示例（列表/表单/主从）。**不新建独立 demo 类**（§13 单一 showcase 约定自本轮生效） | demo 目视评审 + run-checks 全量 |
| P2 | T10b | Mac 主题退役（§12 已确认选项 A）：删除 ElementMacTheme/ElementMacDarkTheme/MacTrafficLights/MacTrafficLightsDemo，清理 33 处 isMacStyle() 分支与 MAC_* 常量，ThemeManager/selfCheck/run-checks 收编为双主题，CHANGELOG 记 breaking change；**须先于 T11 执行**（先拆高度双轨再迁移档位数组，避免返工） | 全量 run-checks；四主题断言矩阵收编为双主题后全部通过 |
| P3 | T11 | SizeTier 统一重载 + 离群修复（§9.2 表） | 全库 run-checks + 受影响组件 selfCheck 更新 |
| P3 | T12 | 档位补齐（TextArea/Segmented/Radio/AutoComplete/FloatField 透传） | 各组件 selfCheck |
| P3 | T13 | 硬编码分批 token 化（§9.3） | 每批 run-checks 全量通过 |
| P3 | T14 | AstChart preferredSize 自治 | demo 移除双设后图表正常渲染 |
| P3 | T15 | ~~10 个 demo 的 section() 迁移示范~~ 已并入 §13 demo 收敛路线（49 个 demo 退役时 section() 复制自然消亡，不再单独迁移） | — |

**验证总纲**：所有新组件 selfCheck 在 `java -ea` 下做精确几何断言（像素级，±1px 容差仅限均分场景）；每批任务完成跑 `run-checks.bat` 全量；对比度规范（WCAG AA）不因本设计新增任何前景/背景组合，无需新增断言。

## 11. 对既有规范的影响

- component-design-guidelines.md：新增"确定性四律"小节（T7）；"禁止魔法常量间距"条款的执行面从组件内部扩展到页面组装层。
- 无规范冲突：间距 token 三层架构、邻近法则、内容显示硬规则（最高优先级——布局原语的"无压缩"契约与其一致）、40/32/28 档位基准全部沿用。
- 零依赖原则保持：全部新增为手写 LayoutManager，不引入第三方库。

## 12. Mac 主题退役（已确认选项 A，2026-09-21）

背景：ElementMacTheme/ElementMacDarkTheme 源自 2026-09-13 macos-style 设计，当前牵连面（实测）：

- **33 处 `isMacStyle()` 视觉分支**分布在约 25 个组件（mac 圆角、mac 标题栏、mac 按压态等，如 `AstAlert.java:266`、`AstDialog.java:172/289`、`AstButton.java:703`），含 MAC_RADIUS/MAC_HEIGHT/MAC_HPAD 等常量，全库 mac 相关引用 82 处；
- **控件高度双轨**：mac 主题把 {40,32,28} 压平为三档均 28——与本设计确定性律 2（尺寸唯一定义、同档同行必然对齐）直接冲突：同一 SizeTier 的几何随主题漂移，且 T11 的 19 处档位数组迁移被迫保留双轨；
- **MacTrafficLights** 组件：AstDialog/AstNotification 的 mac 标题栏使用 + MacTrafficLightsDemo；
- ThemeManager 注册并断言 4 主题矩阵；ComponentShowcase/FrameworkDemo 的主题切换器含 mac 两项。

选项评估（记录备查，已确认选 A）：

| 选项 | 内容 | 评估 |
|---|---|---|
| **A（已确认）完全退役** | 删除 2 个 mac 主题类、MacTrafficLights 及全部 isMacStyle 分支，收编为 light/dark 双主题 | ①消除与确定性律 2 的冲突，{40,32,28} 全主题唯一；②砍掉每新组件的 mac 决策税与 4 主题断言矩阵；③定位收敛——库身份是"Element UI in Swing"，Element 无 mac 变体，桌面原生感不在目标内。代价：v1.0.0 已交付 mac 主题，属**破坏性变更**（CHANGELOG 记 breaking change）；改动约 100+ 处，纯机械清理 |
| B 保留主题、去组件分支 | mac 主题仅剩调色板/圆角 token 差异，高度与内边距对齐标准主题 | 保留 4 主题兼容性、消除高度双轨；但 mac 视觉个性大减（名不符实），仍维护 4 主题断言矩阵 |
| C 维持现状 | 不动 | 与确定性律 2 的冲突持续存在，T11 双轨迁移 |

执行任务为 **T10b**（P2 批次），**必须排在 T11 之前**。

## 13. Demo 收敛路线（本轮不实施，先立约）

现状问题：49 个分散 demo 类与 ComponentShowcase（2156 行总览）并存，同一组件的演示逻辑维护在两处——改组件就要改两次 demo；10 个 demo 还各自复制了私有 `section()`。

目标态（本布局体系落地验收后另立 spec 实施）：

1. **单一入口**：ComponentShowcase 为唯一 demo，49 个分散 demo 类退役；其中有自检价值的断言迁回组件自身 selfCheck，run-checks.bat 的 50 条 demo 条目同步收编（showcase 保留单条）。
2. **多功能展示矩阵**：每个组件的 showcase 页按功能维度分区展示（各构造参数、尺寸档位 LARGE/DEFAULT/SMALL、明暗主题、典型交互），替代"一类 demo 演一个组件"的旧结构。
3. **示例代码查看**：每页提供用法示例代码的查看入口（展示形式与代码来源——内嵌常量还是运行期读取——届时单独设计，本轮不定）。

本轮立即生效的约定：**新内容只进 ComponentShowcase，不新建独立 demo 类**（T10 的"布局"分类页即按此执行）；既有 49 个 demo 在本轮各任务中不做迁移性修改，避免与后续收敛返工。
