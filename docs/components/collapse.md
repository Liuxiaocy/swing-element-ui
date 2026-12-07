# Collapse 折叠面板

可折叠的内容区域，支持同时展开多个，或手风琴模式（同时仅一个展开）。

## 基本用法

`AstCollapse()` 默认非手风琴，可同时展开多项。**所有面板初始都是收起状态**；
点击标题栏任意位置（标题文字或右侧箭头）即可展开/折叠，箭头随之旋转 90°。

> 高度是动画驱动的（220ms easeInOut）：收起时内容区高度为 0，展开时增长到内容首选高度。
> 组件横向总是撑满父容器宽度。

```java
import org.swelement.ui.AstCollapse;
import javax.swing.JLabel;

AstCollapse c = new AstCollapse();
c.addItem("标题一", new JLabel("内容一"));
c.addItem("标题二", new JLabel("内容二"));

// 展开 / 折叠 / 切换
c.expand(0);
c.collapse(1);
c.toggle(1);
```

## 手风琴模式

`new AstCollapse(true)` 为手风琴模式：展开新面板会自动折叠其他已展开面板。

```java
import org.swelement.ui.AstCollapse;
import javax.swing.JLabel;

AstCollapse c = new AstCollapse(true);
c.addItem("标题一", new JLabel("内容一"));
c.addItem("标题二", new JLabel("内容二"));
c.expand(0);
c.expand(1);   // 标题一自动折叠
```

## 监听变化

`addChangeListener` 接收 `Consumer<int[]>`，回调参数为当前所有展开面板的索引数组（多播：多处订阅互不覆盖，按注册序触发；每监听器独立取值一份索引数组）。监听器由组件强引用持有，匿名 lambda 可以直接传入。短命对象监听长命组件时，在销毁时调用 `remove`。旧单槽 `setChangeListener` 已弃用（行为不变）。

```java
import org.swelement.ui.AstCollapse;
import javax.swing.JLabel;
import java.util.Arrays;
import java.util.function.Consumer;

AstCollapse c = new AstCollapse();
c.addItem("标题一", new JLabel("内容一"));
c.addItem("标题二", new JLabel("内容二"));
Consumer<int[]> onOpen = openIndices -> System.out.println("当前展开：" + Arrays.toString(openIndices));   // 监听器由组件强引用持有
c.addChangeListener(onOpen);
c.expand(0);                        // 回调 [0]
c.removeChangeListener(onOpen);     // 成对注销
```

## Collapse 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| accordion | 手风琴模式（同时仅一个展开） | boolean | true / false | false |
| items | 面板集合（addItem 追加） | — | — | — |

## 运行时项变更（W10）

`removeItem` / `clearItems` 运行时增删折叠项。展开状态挂在项本体上（isOpen 随项走）：
删除后其余项的展开语义按新序自然重映射——原 idx 之后的项 `isOpen(newIdx-1)` 语义不变；
项内捕获的标题点击索引随位移重标定（点标题 toggle 的恒是新序索引）。程序性结构变更
**不发** change 事件（与 AstSegmented 选中钳制同口径）：监听方按需主动读 `getOpenIndices()` 取新序。

```java
import org.swelement.ui.AstCollapse;
import javax.swing.JLabel;

AstCollapse c = new AstCollapse();
c.addItem("标题一", new JLabel("内容一"));
c.addItem("标题二", new JLabel("内容二"));
c.expand(1);                         // 展开「标题二」
c.removeItem(0);                     // 删首项：「标题二」位移到 idx 0，展开状态保持
int[] open = c.getOpenIndices();     // → [0]（不发 change 事件——按需主动读）
c.clearItems();                      // 全清：项面板与间距 strut 一并摘除，展开状态随项消失
```

## Collapse 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| addItem | 追加面板（title / content 不可为 null） | String title, JComponent content | void |
| removeItem | 移除第 idx 个折叠项（W10：展开语义按新序重映射、标题点击索引重标定；程序性变更不发 change 事件；越界抛 IndexOutOfBoundsException） | int idx | void |
| clearItems | 清空全部折叠项（W10：不发 change 事件） | — | void |
| setAccordion | 设置手风琴模式 | boolean a | void |
| isAccordion | 是否手风琴模式 | — | boolean |
| expand | 展开指定面板（越界抛 IndexOutOfBoundsException） | int idx | void |
| collapse | 折叠指定面板（越界抛 IndexOutOfBoundsException） | int idx | void |
| toggle | 切换指定面板（越界抛 IndexOutOfBoundsException） | int idx | void |
| isOpen | 指定面板是否展开 | int idx | boolean |
| getItemCount | 面板数量 | — | int |
| getOpenIndices | 当前展开的面板索引数组 | — | int[] |
| addChangeListener / removeChangeListener | 注册 / 注销展开折叠变化监听（监听器由组件强引用持有，匿名 lambda 可直接传入，注册序触发；add(null) 抛 IAE、remove(null) 无操作；每监听器独立取值索引数组） | Consumer\<int[]\> l | void |
| setChangeListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addChangeListener / removeChangeListener | Consumer\<int[]\> l | void |

## 懒加载单项重测（W15-T1）

`refreshItem(int)` 按**当前内容**现测项高——项高在构造期定格，内容异步装回（如详情懒加载）
后调用一次即可让项高按新内容增长；与构造同式钳 40px 下限；越界抛 IndexOutOfBoundsException。

```java
import org.swelement.ui.AstCollapse;
import javax.swing.JLabel;

AstCollapse collapse = new AstCollapse(false);
JLabel lazy = new JLabel("占位：内容尚未加载");
collapse.addItem("懒加载详情", lazy);
collapse.expand(0);

lazy.setText("装回的真实内容（行甲）");   // 异步取回后改内容
collapse.refreshItem(0);                  // 重测项高——按新内容增长
