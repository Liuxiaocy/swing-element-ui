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

## 视觉与实现

- 壳体/头部/附加区/边框阴影全沿用 AstCard 既有 token；页签沿 AstTabs token——本件零裸数字。
- 加载覆盖 = AstSkeleton TEXT(3) 顶对齐；与折叠态正交（折叠时 body 整体隐藏，切换无视觉变化）。
- AstCard.getPreferredSize 不计入隐藏内容（折叠收缩的实现基础，批十语义补丁）。
- i18n 组件级仅折叠钮双态 2 键（section-card.collapse/expand）。

## V1 边界

- 折叠瞬时切换（展开动画 V2）；无 split 分栏（V2）；页签内容不支持关闭页。

## 自检

`java -ea -cp out org.swelement.composite.AstSectionCard`——构造 IAE/单内容装配/页签装配与逐页填充/模式互斥双向/选中页签/附加区/折叠（瞬时收缩 + 非折叠模式 IAE + 钮文案双态）/加载三态卡/折叠×加载正交/双主题渲染烟雾。
