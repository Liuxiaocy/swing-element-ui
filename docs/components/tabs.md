# Tabs 标签页

分隔内容上有关联但属于不同类别的数据集合。

## 基本用法

基础的标签页用法。

![基本用法](../screenshots/tabs-default.png)

```java
import org.swelement.ui.AstTabs;
import javax.swing.JPanel;
import javax.swing.JLabel;

// 创建标签页
AstTabs tabs = new AstTabs(new String[]{"用户管理", "配置管理", "角色管理", "定时任务补偿"}, 0);

// 添加内容面板
JPanel panel1 = new JPanel();
panel1.add(new JLabel("用户管理内容"));
tabs.addTab("用户管理", panel1);

// 监听标签切换
tabs.addChangeListener(e -> {
    int index = tabs.getSelectedIndex();
    String title = tabs.getSelectedTitle();
    System.out.println("切换到: " + title);
});
```

## 竖向模式（侧栏）

通过 `setMode(AstTabs.MODE_VERTICAL)` 将标签页切换为竖向侧栏：标签自上而下排列在左侧，选中项左侧显示主色竖条，内容面板显示在右侧。可用 ↑ / ↓ 方向键切换标签（水平模式为 ← / →）。侧栏宽度默认 200，可用 `setSidebarWidth` 调整。

```java
import org.swelement.ui.AstTabs;
import javax.swing.JPanel;
import javax.swing.JLabel;

// 创建标签页并切换为竖向侧栏
AstTabs tabs = new AstTabs(new String[]{"概览", "订单", "商品"}, 0);
tabs.setMode(AstTabs.MODE_VERTICAL);   // 切换为竖向侧栏
tabs.setSidebarWidth(200);             // 可选：调整侧栏宽度（默认 200）

JPanel panel1 = new JPanel();
panel1.add(new JLabel("概览内容"));
tabs.addTab("概览", panel1);
```

## 可关闭标签（阶段三收尾 B1）

可关闭标签在标题尾部绘制 **×** 关闭图标（`AstIcon.CLOSE` 矢量，非文本元素 ≥3:1 派生墨），
自绘命中区 = **标题尾部 16px**（图标 12px 居中其中，与绘制同一套几何）——点标题其余区域
仍是选中，点 × 关闭该标签。可关闭标签整体宽度相应加宽 16px（滑动指示条仍以标题文字为中心）。

```java
import org.swelement.ui.AstTabs;
import javax.swing.JPanel;

AstTabs tabs = new AstTabs(new String[]{"概览", "订单", "消息"}, 0);
tabs.addTab("订单", new JPanel());
tabs.addTab("消息", new JPanel());
tabs.setTabClosable(2, true);            // 「消息」可关闭（默认 false）
tabs.addTabCloseListener(i -> System.out.println("关闭了第 " + i + " 个标签"));  // 多监听器
tabs.removeTab(2);                        // 程序化关闭（与点 × 等价，触发同一批监听器）
```

### 关闭语义

- `removeTab(index)` 移除标签与内容面板，越界抛 `IllegalArgumentException`（消息附值）；
  关闭监听器收到**移除前**的索引（`addTabCloseListener` 多监听器，`removeTabCloseListener` 移除）；
- **关闭选中的标签 → 焦点（选中）移到相邻标签**：优先后继，末位取前驱，并触发
  `ChangeListener`；关闭选中之前的标签 → 选中索引左移（原选中保持）；之后 → 选中不变；
- 关闭非选中的标签不改变选中；
- 全部关闭后回到空表（`getSelectedTitle()` 为 null），再 `addTab` 恢复正常。

## Tabs 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| tabTitles | 标签标题数组 | String[] | — | — |
| initialIndex | 初始选中索引 | int | — | 0 |
| mode | 标签排列方向 | int | horizontal（0）/ vertical（1） | horizontal（0） |
| sidebarWidth | 竖向模式侧栏宽度（仅竖向生效） | int | > 0 | 200 |

## Tabs 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| addTab | 添加标签页 | String title, JComponent panel | void |
| removeTab | 移除标签页（关闭选中项则焦点移相邻；越界抛 IllegalArgumentException 附值） | int index | void |
| setTabClosable | 设置标签是否可关闭（标题尾部 × 命中区；越界抛 IllegalArgumentException 附值） | int index, boolean closable | void |
| isTabClosable | 查询标签是否可关闭 | int index | boolean |
| addTabCloseListener | 添加关闭监听器（多监听器，收移除前索引） | Consumer&lt;Integer&gt; l | void |
| removeTabCloseListener | 移除关闭监听器 | Consumer&lt;Integer&gt; l | void |
| getSelectedIndex | 获取当前选中索引 | — | int |
| setSelectedIndex | 设置选中索引 | int i | void |
| getSelectedTitle | 获取当前选中标题 | — | String |
| addChangeListener | 添加切换监听器 | ChangeListener l | void |
| setMode | 设置排列方向（非法值抛 IllegalArgumentException） | int m（`MODE_HORIZONTAL` / `MODE_VERTICAL`） | void |
| getMode | 获取当前排列方向 | — | int |
| isVertical | 是否为竖向（侧栏）模式 | — | boolean |
| setSidebarWidth | 设置竖向侧栏宽度（≤0 抛 IllegalArgumentException） | int w | void |

## 点击事件（W6 批次 B）

`addTabClickListener(Consumer<Integer>)` / `removeTabClickListener(...)`：mouseReleased
左键、无拖拽（<4px）且命中表头标签时回调页序——**含重复点当前页**（@tab-click 口径，
与 `setSelectedIndex` 的同序忽略解耦）；× 关闭区 / 禁用标签 / 组件禁用不派发（既有语义
优先）。A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，请以页面
字段或 `putClientProperty` 挂事件源保持引用。

```java
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.swelement.ui.AstTabs;

AstTabs tabs = new AstTabs();
tabs.addTab("用户管理", new JPanel());
tabs.addTab("配置管理", new JPanel());
final java.util.function.Consumer<Integer> onTab = new java.util.function.Consumer<Integer>() {
    public void accept(Integer tab) {
        System.out.println("点击页签 " + tab);   // 含重复点当前页；×/禁用不派发
    }
};
tabs.addTabClickListener(onTab);   // onTab 须保持外部引用（A5 弱引用纪律）
```

## 标题 setter 与离开前拦截（W14-T4）

`setTabTitle(int index, String title)`：运行时改写页签标题（越界 IAE 附值，checkTabIndex 家族口径）——指示条宽随新文字重排（新文字宽 + IND_EXTRA）、命中几何实时计算无缓存（改非选中页标题 → 前驱变宽 → 指示条 x 按新几何重排）。`setBeforeLeaveListener(java.util.function.Predicate<Integer> l)`：切页拦截器——入参 = 目标页索引，返回 false 否决本次切页（selected/cards/动画/change 事件全部不动）。**三入口统一拦截**（行为声明见 CHANGELOG）：编程 `setSelectedIndex` / 键盘方向键（keyPressed→moveActive）/ 点击表头——单点收口于 `setSelectedIndex` 的「范围/同序守卫之后、状态变更之前」；**× 关闭是独立通路不受拦**（`removeTab` 直达，结构性不征询）；同序（i==selected）与越界不征询（非「离开」语义）；null 清除（默认放行）。

```java
import javax.swing.JPanel;
import org.swelement.ui.AstTabs;

AstTabs tabs = new AstTabs();
tabs.addTab("总览", new JPanel());
tabs.addTab("明细", new JPanel());
tabs.addTab("受限页", new JPanel());
tabs.setTabTitle(2, "审计报告");   // 运行时改标题（指示条宽/命中几何重排）
tabs.setBeforeLeaveListener(new java.util.function.Predicate<Integer>() {
    public boolean test(Integer target) {
        return target < 2;   // 第 3 页（索引 2）一律否决——三入口均被拦；× 关闭不征询
    }
});
```
