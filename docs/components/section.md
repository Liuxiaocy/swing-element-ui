# Section 区块骨架

「标题 + 说明 + 内容」的页面分区容器：排版预设（标题副标题档、说明小字档）与内容
堆叠列一体成型，替代各页手写 section() 辅助方法。

## 基本用法

```java
import javax.swing.JTable;
import org.swelement.ui.AstSection;

AstSection sec = new AstSection("基础用法", "展示常规用法");
sec.add(new JTable(3, 3));          // 内容块（纵向堆叠，块间 MD(16)）

AstSection simple = new AstSection("仅标题");   // 说明可省（空串/null 不显示说明行）
simple.add(new JTable(1, 1));
```

## 排版

- 标题（getFontSubtitle 档）- 说明 XS(4) - 内容 MD(16)；内容块之间 MD(16)——全走
  主题 token，主题切换时字体与前景色跟随刷新；
- 区块底部大间距（section 档）由外部 [Column](column.md) gap 或页面承担——Section
  自身不带底部间距，避免双层间距叠加；
- 索引/约束式 add（add(c,int)/add(c,constraints)/add(name,c)）一律委托内容列——
  直落本组件会顶掉 BorderLayout 的内容布局槽（静默丢内容）。

## 方法

| 方法 | 说明 |
|---|---|
| `AstSection(title)` | 仅标题区块 |
| `AstSection(title, description)` | 标题 + 说明（说明空串/null 不显示） |
| `add(c)` | 追加内容块（各 add 形态均委托内容列） |
| `getContentColumn()` | 内容堆叠容器（高级用法：直接操作内部 [Column](column.md)） |
| `getTitle()` / `getDescription()` | 标题 / 说明读回（W11；仅标题构造时说明为 null） |

对照：组合层的 [SectionCard](sectioncard.md)（批十）是带折叠/页签/加载覆盖的聚合卡；
本组件是基础层的纯排版骨架。

自检：`java -ea -cp out org.swelement.ui.AstSection`

## 标题与说明写口（W15-T3）

`setTitle(String)` 标题实写重排（null 落空串——AstCard 同口径）；`setDescription(String)`
说明行写口：非 null 显示说明行（首选高追加说明行高），`null` 隐藏说明行且首选高回落、
`getDescription()` 读回 null；构造期无说明的 Section 可后补说明（desc 惰性显示通道）。

```java
import org.swelement.ui.AstSection;

AstSection section = new AstSection("部署检查单", "构建期说明行");
section.setTitle("部署检查单（已改写）");     // 标题标签实写+重排
section.setDescription("说明行已改写");       // 说明行可见
String t = section.getTitle();               // -> "部署检查单（已改写）"
section.setDescription(null);                // 隐藏说明行，首选高回落
String d = section.getDescription();         // -> null
