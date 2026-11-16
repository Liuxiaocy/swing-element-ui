# Menu 导航菜单

为网站提供导航功能的菜单。

## 基本用法

默认是水平顶栏导航菜单。

![基本用法](../screenshots/menu-default.png)

```java
import org.swelement.ui.AstMenu;

// 创建导航菜单（默认水平顶栏）
AstMenu menu = new AstMenu();

// 添加菜单项
menu.addMenuItem("首页", () -> {
    System.out.println("点击首页");
});

menu.addMenuItem("新闻", () -> {
    System.out.println("点击新闻");
});

// 设置当前激活项
menu.setActive(0);
```

## 竖向模式（侧栏）

通过 `setMode(AstMenu.MODE_VERTICAL)` 将菜单切换为竖向侧栏：条目自上而下排列、激活项左侧显示主色竖条；可用 ↑ / ↓ 方向键在**可见行**（父项 + 已展开的子项）间移动激活项。侧栏宽度默认 200。 200，可用 `setSidebarWidth` 调整。

```java
import org.swelement.ui.AstMenu;

AstMenu menu = new AstMenu();
menu.setMode(AstMenu.MODE_VERTICAL);      // 切换为竖向侧栏
menu.setSidebarWidth(200);               // 可选：调整侧栏宽度
menu.addMenuItem("首页", () -> System.out.println("首页"));
menu.addMenuItem("新闻", () -> System.out.println("新闻"));
menu.setActive(0);
```

## 密度定位

菜单采用**紧凑密度**（有意为之，非 EP 默认值）：

| 行 | 高度 | 说明 |
|----|------|------|
| 水平顶栏 / 竖向父项 | 40px | 与竖向 Tabs、本库控件默认档同节奏 |
| 竖向子项 | 36px | 子项比父项密一档，用密度差承载层级信息 |

本库定位信息密集型侧栏导航，Element Plus 侧栏菜单的 56/50px 行高偏疏，故不照搬。

## 子菜单

包含下拉子菜单的导航菜单。**两种模式行为不同**：

| 模式 | 子菜单呈现 |
|------|-----------|
| 水平顶栏 | 点击父项**向下弹出**浮层 |
| 竖向侧栏 | **内联手风琴**：点击父项就地展开子项（内嵌、高度带 220ms 动画），再点一次收起；同一时刻只展开一项 |

竖向模式下父项右侧有展开箭头（收起时指向右、展开时指向下），子项缩进显示；
**选中的子项会高亮**（浅主色底 + 主色文字），激活竖条也会对准该子项行 —— 一眼就能看出当前选的是哪个。

![子菜单](../screenshots/menu-sub.png)

```java
import org.swelement.ui.AstMenu;

AstMenu menu = new AstMenu();

// 添加带子菜单的导航项
menu.addSubMenu("文档中心",
    new String[]{"快速入门", "开发者指南", "API 手册", "常见问题"},
    new Runnable[]{
        () -> System.out.println("快速入门"),
        () -> System.out.println("开发者指南"),
        () -> System.out.println("API 手册"),
        () -> System.out.println("常见问题")
    });

menu.setActive(0);
```

### 竖向手风琴

```java
import org.swelement.ui.AstMenu;

AstMenu side = new AstMenu();
side.setMode(AstMenu.MODE_VERTICAL);
side.addMenuItem("控制台", () -> System.out.println("控制台"));
side.addSubMenu("系统设置",
    new String[]{"权限配置", "操作日志", "数据备份"},
    new Runnable[]{null, null, null});

side.toggleExpanded(1);                 // 展开第 1 项（再调一次收起）
int open = side.getExpandedIndex();     // 当前展开的父项；-1 = 全收起
side.setActive(1, 0);                   // 精确激活到第 1 项的「权限配置」
```

> 竖向模式下 `setExpanded` / `toggleExpanded` 只对**带子菜单**的项生效；横向模式调用它们无效果
> （横向子菜单走弹层，没有内联展开态）。

## 禁用状态

禁用状态的菜单。

```java
import org.swelement.ui.AstMenu;

AstMenu menu = new AstMenu();
menu.setEnabled(false);

menu.addMenuItem("首页", () -> {
    System.out.println("点击首页");
});
```

## Menu 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| mode | 菜单朝向 | int | MODE_HORIZONTAL / MODE_VERTICAL | MODE_HORIZONTAL |
| sidebarWidth | 竖向模式侧栏宽度 | int | — | 200 |

## Menu 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| addMenuItem | 添加菜单项 | String label, Runnable action | void |
| addSubMenu | 添加带子菜单的项 | String label, String[] subLabels, Runnable[] subActions | void |
| setActive | 设置当前激活**父项** | int index | void |
| setActive | 设置激活项（可精确到子项） | int parent, int sub（-1 = 只选父项） | void |
| getActiveIndex | 当前激活父项索引 | — | int |
| getActiveSubIndex | 当前激活子项索引（-1 = 未选子项） | — | int |
| setExpanded | 展开指定父项（手风琴，自动收起其它）；-1 = 全收起。仅竖向有效 | int index | void |
| toggleExpanded | 切换父项展开态。仅竖向 + 该项有子菜单时有效 | int index | void |
| getExpandedIndex | 当前展开的父项；-1 = 全收起 | — | int |
| isExpanded | 指定父项是否展开中 | int index | boolean |
| setMode | 设置菜单朝向（水平 / 竖向） | int mode | void |
| isVertical | 是否为竖向模式 | — | boolean |
| setSidebarWidth | 设置竖向侧栏宽度 | int w | void |


## 高级交互（2026-10-23）

- **子菜单 hover 延迟展开**（横向模式）：悬停带子菜单的父项停驻 `getDelayMenuOpen()`（默认 300ms）自动展开；命中变化/移出/点击即取消（扫过不误开）。点击父项仍即时展开。

## 动态增删与项级禁用（W14-T4）

`removeMenuItem(int index)`：删项（越界 IOOBE 附值）——hover/expand 通道键缓存重建、**已展开子菜单全部收起**（expand 通道按索引命名，平移语义不保——收起最稳）、active 映射同步（删选中之前项前移 / 删选中项本身清除）。`clearMenuItems()`：清空 + active 清除 + 容器 AccessibleName 清名（空表幂等 no-op）。`setItemEnabled(int, boolean)` / `isItemEnabled(int)`：项级禁用（越界 IOOBE）——禁用行**鼠标点击不可触发**（触发路径仅 mousePressed 已门控；程序化 `setActive` / 键盘高亮不阻断），墨色走禁用灰显（light 保留历史值，dark 派生 ≥4.5 对比度），选中态保持高亮优先。

```java
import org.swelement.ui.AstMenu;

AstMenu menu = new AstMenu();
menu.addMenuItem("生产看板", null);
menu.addMenuItem("质量分析", null);
menu.addMenuItem("设备台账", null);
menu.setItemEnabled(1, false);   // 项级禁用：该行点击不可触发（isItemEnabled(1) == false）
menu.removeMenuItem(0);          // 删首项：其余项前移、active 映射同步、已展开子菜单全收
menu.clearMenuItems();           // 清空 + active 清除 + AccessibleName 清名
```
