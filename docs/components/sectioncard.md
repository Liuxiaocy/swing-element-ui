# SectionCard 区块卡

组合层（`org.swelement.composite` 包）：**区块卡**——ProCard 对应，可折叠 / 页签 / 加载覆盖的卡片聚合件。聚合既有基础件：壳 = AstCard（bordered + hover shadow，头部承载业务附加区与折叠钮），页签体 = AstTabs，加载覆盖 = AstSkeleton（动画仅加载期间运行——零空闲时钟）。

## 快速开始

```java
import org.swelement.composite.AstSectionCard;

AstSectionCard card = new AstSectionCard("设备总览");
card.setCollapsible(true);          // 头部最右出现折叠钮（文案双态：折叠/展开）
card.setContent(new javax.swing.JPanel());   // 单内容模式
card.setLoading(true);              // 取数期间骨架覆盖内容区
card.setLoading(false);
```

## 页签模式

内容模式互斥（后设生效）：setTabs 进入页签模式（单内容失效移除），setContent 回单内容（页签体移除）。

```java
import org.swelement.composite.AstSectionCard;

AstSectionCard card = new AstSectionCard("趋势");
card.setTabs("实时", "历史");        // 声明页签（内容占位空面板）
card.setTabContent(0, new javax.swing.JPanel());  // 逐页装配（越界/单内容模式 IAE）
card.setTabContent(1, new javax.swing.JPanel());
card.setSelectedTab(1);              // 选中页签（委托 AstTabs）
int n = card.getTabCount();          // 单内容模式为 0
```

## 头部附加区与折叠

```java
import org.swelement.composite.AstSectionCard;

AstSectionCard card = new AstSectionCard("产能统计");
card.addExtra(new javax.swing.JLabel("T3 工位"));   // 头右侧（折叠钮左侧）
card.setCollapsible(true);
card.setCollapsed(true);            // 折叠：瞬时收缩（首选高≈标题栏；展开动画 V2 申报）
boolean c = card.isCollapsed();
```

## 折叠动画与 split 分栏（V2）

折叠经 `collapse` 通道动画（animBase 档 + easeInOut；progress 1=展开 0=收起）——`setCollapsed` 状态语义即时、视觉随动画收敛；全局禁动画直接跳终值（瞬时）。

```java
import org.swelement.composite.AstSectionCard;

AstSectionCard card = new AstSectionCard("分栏示例");
card.setSplit(new javax.swing.JLabel("左件"), new javax.swing.JLabel("右件"));   // 水平分栏（AstSplit 可拖拽）
card.setCollapsible(true);
card.setCollapsed(true);   // 动画收缩；setCollapsed(false) 动画展开
```

setSplit 为第三内容模式（与 setContent/setTabs 互斥、后设生效）；方向经
`setSplitOrientation(javax.swing.JSplitPane.VERTICAL_SPLIT)` 切上下分栏（分栏态即时生效并记忆，
批十四 V2）。

## 视觉与实现

- 壳体/头部/附加区/边框阴影全沿用 AstCard 既有 token；页签沿 AstTabs token——本件零裸数字。
- 加载覆盖 = AstSkeleton TEXT(3) 顶对齐；与折叠态正交（折叠时 body 整体隐藏，切换无视觉变化）。
- AstCard.getPreferredSize 不计入隐藏内容（折叠收缩的实现基础，批十语义补丁）。
- i18n 组件级仅折叠钮双态 2 键（section-card.collapse/expand）。

## 边界

- ~~折叠展开动画 / split 分栏~~：批十二 V2 已内建（见上节）；
- ~~split 仅水平~~：批十四 V2 已支持垂直；页签内容不支持关闭页。

## 自检

`java -ea -cp out org.swelement.composite.AstSectionCard`——构造 IAE/单内容装配/页签装配与逐页填充/三模式互斥（内容/页签/split）/选中页签/附加区/折叠（动画收缩 + 非折叠模式 IAE + 钮文案双态 + **进度中值高度 + 禁动画瞬时**）/加载三态卡/折叠×加载正交/split 装配与 IAE/双主题渲染烟雾。

## 页签/折叠回调与运行时改题（W17-T4）

`setOnTabChanged(BiConsumer<Integer,Integer>)`——AstTabs 三入口（点击表头/键盘方向键/程序
`setSelectedTab`）单点收口 (old,new)：仅实际变化触发（同页签重选 AstTabs 同序忽略）；
`setTabs` 装配初选第 0 页为基线**不触发**；回调清除期间基线仍无条件追踪（重挂后首次切换收
正确 (old,new)）。`setOnCollapsedChanged(Consumer<Boolean>)`——程序 `setCollapsed` 与折叠钮
点击同路（仅实际翻转触发；`setCollapsible(false)` 内部展开收口同样触发；回调随状态语义
即时触发、视觉随动画收敛）。`setTitle(String)`——补转发 ui/AstCard 运行时改题口（构造期
空白题 IAE、运行时允许 null/空串；`getTitle()` 读回同源）。

```java
import org.swelement.composite.AstSectionCard;
import java.util.ArrayList;
import java.util.List;

final AstSectionCard card = new AstSectionCard("区块卡");
final List<Integer[]> tabs = new ArrayList<Integer[]>();
card.setOnTabChanged(new java.util.function.BiConsumer<Integer, Integer>() { public void accept(Integer o, Integer n) {
    tabs.add(new Integer[]{o, n});
} });
final List<Boolean> folds = new ArrayList<Boolean>();
card.setOnCollapsedChanged(new java.util.function.Consumer<Boolean>() { public void accept(Boolean b) {
    folds.add(b);
} });
card.setTabs("实时", "历史");   // 装配初选第 0 页为基线不触发
card.setSelectedTab(1);          // -> tabs=[(0,1)]（三入口单点收口）
card.setSelectedTab(1);          // 同页签重选不重发
card.setCollapsible(true);
card.setCollapsed(true);         // -> folds=[true]（仅实际翻转）
card.setCollapsed(true);         // 同态不回调
card.setTitle("新题");
String t = card.getTitle();      // -> "新题"（getTitle 读回同源）
```

自检：`java -ea -cp out org.swelement.composite.AstSectionCard`
