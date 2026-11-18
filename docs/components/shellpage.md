# ShellPage 工作台壳

组合层（`org.swelement.composite` 包）聚合组件：**中后台工作台壳**——
Ant Design ProLayout + PageContainer 对应。三段式壳：顶栏（折叠钮 + 产品名 +
弹性 + 右侧用户区）/ 可折叠侧栏（宽版 = 滚动竖向 [AstMenu](menu.md) 手风琴，
折叠 = 一级图标列）/ 内容栈（CardLayout 换页，每页自带面包屑 + 页标题的
PageContainer 结构）。菜单树声明式一次接完，选中联动 / 面包屑 / 换页全部内建。

## 快速开始

`NavItem(id, title, content)` 树经 `setNav` 一次装配——content 为 null 即纯组节点，
含内容的节点各得一张内容卡；装配后自动落 DFS 首个含内容页（ProLayout 同款）：

```java
import java.util.Arrays;
import javax.swing.JFrame;
import javax.swing.JLabel;
import org.swelement.composite.AstShellPage;

JLabel overview = new JLabel("概览页");
JLabel devices = new JLabel("设备页");
JLabel spc = new JLabel("SPC 页");
AstShellPage shell = new AstShellPage();
shell.setTitle("MES 控制台");                 // 顶栏产品名 = 面包屑根（未设取 i18n shell.title.default）
shell.setNav(Arrays.asList(
        new AstShellPage.NavItem("dash", "仪表盘", null)      // 组节点：content = null
                .child(new AstShellPage.NavItem("dash.overview", "概览", overview))
                .child(new AstShellPage.NavItem("dash.devices", "设备", devices)),
        new AstShellPage.NavItem("quality", "质量", null)
                .child(new AstShellPage.NavItem("quality.spc", "SPC", spc))));
java.util.function.Consumer<String> onNav = id -> System.out.println("当前页: " + id);   // 强引用持有（弱引用多播）
shell.addPageChangeListener(onNav);            // 自动落首叶即触发一次
shell.showPage("quality.spc");                 // 菜单选中 + 面包屑「MES 控制台 › 质量 › SPC」联动
JFrame frame = new JFrame();
frame.setContentPane(shell);                   // 直接作为窗口内容：顶栏/侧栏/内容栈三段齐备
frame.setSize(1000, 640);
```

## API

| 方法 | 说明 |
|------|------|
| `AstShellPage()` | 构造空壳（顶栏 + 双态侧栏 + 空内容栈）；内容经 `setNav` / `setContent` 装配 |
| `NavItem(String id, String title, JComponent content)` | 菜单项/页面声明单元；id 树内唯一（重复 IAE 附 id）、title 非 null、content 为 null = 纯组节点 |
| `NavItem.child(NavItem c)` / `children()` | 追加二级子项（链式）/ 子项快照；child(null) IAE |
| `NavItem.icon(AstIcon.Type icon)` | 折叠图标列图标键（未设回退 MORE 三点） |
| `setTitle(String t)` | 顶栏产品名（面包屑根同步刷新；null IAE） |
| `setUserArea(JComponent c)` | 顶栏右区（头像/退出按钮自备）；null = 清除 |
| `setNav(List<NavItem> nav)` | 菜单模式：树 → 竖向 AstMenu（unique-open 手风琴）+ 图标列 + 每个含内容节点一张卡；自动落 DFS 首叶并触发一次 onPageChanged。与 `setContent` 互斥**后设生效**；nav null / 含 null / 树内 id 重复 IAE |
| `setContent(JComponent c)` | 直内容模式：内容不经菜单/面包屑/页头直接铺满（侧栏整体隐藏、折叠钮禁用、getCurrentPageId 置 null 不触发回调）；null IAE |
| `showPage(String id)` | 换页：内容栈换卡 + 菜单选中联动（含自动展开父组）+ 面包屑刷新；仅页 id 实际变化触发 onPageChanged；未知 id IAE 附 id |
| `getCurrentPageId()` | 当前页 id（无页/直内容模式为 null） |
| `addPageChangeListener(Consumer<String> l)` / `removePageChangeListener(Consumer<String> l)` | 注册 / 注销页变化监听（A5 弱引用多播，注册序触发；仅实际变化触发，同 id 重复 showPage 不触发；add(null) IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） |
| `setOnPageChanged(Consumer<String> l)` | **已弃用**（A5 单槽遗留口，二次注册覆盖；原名 setOn 实为事件类）——改用 addPageChangeListener / removePageChangeListener；null IAE |
| `setCollapsed(boolean b)` / `isCollapsed()` | 折叠/展开侧栏（仅菜单模式有效）：折叠 = 32px 图标列（宽 = `getControlHeight(DEFAULT)`），展开 = 200px 宽版菜单（`WIDE_NAV_WIDTH`）；折叠钮 tooltip 随状态切换 |

## 结构语义（读源裁定）

- **双态侧栏**：AstSplit（JSplitPane 包装）无单侧隐藏 API（分隔线常驻、160px
  首组件最小宽钳制与 32px 图标列冲突），按备选通道落 **CardLayout 双态侧栏**
  ——宽版 = 滚动竖向 AstMenu / 折叠 = 一级图标列；侧栏右缘与顶栏底 1px
  `borderBase` 分隔线自绘（不占布局 insets，保证顶栏高/折叠宽严格等于 token 派生值）。
- **菜单选中接线**：AstMenu 无选中监听 API——叶子经 item action 回调 `showPage(id)`，
  `showPage` 反向 `menu.setActive(parent, sub)` 同步选中（含自动展开父组）；
  图标列点击 = 叶子换页 / 组节点回展宽版侧栏。
- **面包屑**：每页页头经 `AstBreadcrumb.setItems` 整表刷新——根 = 产品名 +
  NavItem 树路径逐级标题；`setTitle` 后全量重建。
- **间距全 token**：顶栏高 = `getControlHeight(DEFAULT)` + 2×`getSpaceSm()`；
  每页四边 = `getSpaceMd()`、页头↔内容 = `getSpaceSm()`、页头内 = `getSpaceXs()`。

## V1 边界

- 菜单树支持**两级**（三级以深子项忽略仍显示自身）；
- 页头操作区为预留位不设 API；侧栏 logo 区预留不做；
- `setNav` 后重建新 AstMenu 实例（其无条目清空 API；同一树可重复 setNav）；
- 多标签页不做（[AstTabs](tabs.md) 另行）。

自检：`java -ea -cp out org.swelement.composite.AstShellPage`
（Showcase 演示：「聚合组件 → 工作台壳」，三组菜单树 + userArea + 折叠切换 + 页回显）

## 动态页树与页头操作区（W17-T4）

`addPage(String parentId,NavItem)`——nav 静态树外增量挂载：父级按 id 现树定位（含组节点与
页节点；未知 IAE 附 id），id 全树唯一校验（重复 IAE），校验全过才落树（原子）；挂载后按现
树重建菜单/图标列/页卡，**当前页保持**（仍树内则原位恢复且不触发页变化回调）。
`removePage(String id)`——摘节点及其整个子树（页附加区注册项同步清出）；移除当前显示页
**退到父级页或首页**（父级含内容则退父级页，父级为组节点或顶层 → 现树 DFS 首个含内容页；
全树无页置 null；移除非当前页时当前页保持）。`setPageExtra(String id,JComponent)`——页头
操作区写口（页标题行右侧业务自备组件；页卡装配时回挂、addPage/removePage 重建后存活；
null=清除；组节点/未知 id IAE 附 id）。

```java
import org.swelement.composite.AstShellPage;
import java.util.Arrays;
import javax.swing.JLabel;

AstShellPage shell = new AstShellPage();
shell.setNav(Arrays.asList(
        new AstShellPage.NavItem("prod", "生产", null)
                .child(new AstShellPage.NavItem("prod.orders", "工单列表", new JLabel("工单页")))));
shell.addPage("prod", new AstShellPage.NavItem("prod.weekly", "周报表", new JLabel("周报页")));
shell.showPage("prod.weekly");
String cur = shell.getCurrentPageId();   // -> "prod.weekly"
shell.setPageExtra("prod.weekly", new javax.swing.JButton("导出"));   // 页头操作区（重建后存活）
shell.removePage("prod.weekly");   // 摘除当前页：父级为组节点 -> 退 DFS 首个含内容页
String fallback = shell.getCurrentPageId();   // -> "prod.orders"
```

自检：`java -ea -cp out org.swelement.composite.AstShellPage`
