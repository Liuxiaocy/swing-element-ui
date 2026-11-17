# Timeline 时间线

可视化地呈现时间流信息。

## 基本用法

垂直展示带有时间戳的事件序列。未设置图标时，节点为 12px 类型色实心圆点。

```java
import org.swelement.ui.AstTimeline;
import java.util.ArrayList;
import java.util.List;

List<AstTimeline.Item> items = new ArrayList<AstTimeline.Item>();
items.add(new AstTimeline.Item("2026-08-01", "项目启动", "确定范围与目标", AstTimeline.Type.PRIMARY));
items.add(new AstTimeline.Item("2026-08-10", "P1 完成", "全部组件完成并自检通过", AstTimeline.Type.SUCCESS));
items.add(new AstTimeline.Item("2026-08-21", "P2 进行中", AstTimeline.Type.WARNING));

AstTimeline timeline = new AstTimeline(items);
```

## 带图标的时间线

给 `Item` 传入 `AstIcon.Type` 后，节点会**放大到 20px**：类型色圆底 + 内部 16px 白色图标。
未设置图标的条目仍是 12px 实心圆点，两者可在同一条时间线里混排。

```java
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstTimeline;
import java.util.ArrayList;
import java.util.List;

List<AstTimeline.Item> items = new ArrayList<AstTimeline.Item>();
// 带图标（无描述）
items.add(new AstTimeline.Item("2026-08-01", "账号注册", AstTimeline.Type.PRIMARY, AstIcon.Type.USER));
// 带图标 + 描述
items.add(new AstTimeline.Item("2026-08-05", "资料审核", "人工复核中", AstTimeline.Type.WARNING, AstIcon.Type.EYE));
// 不带图标：仍是 12px 圆点
items.add(new AstTimeline.Item("2026-08-12", "已归档", AstTimeline.Type.INFO));

AstTimeline timeline = new AstTimeline(items);
```

## Timeline 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| items | 时间线条目列表（不可为空，元素不可为 null） | List\<Item\> | — | — |

## Timeline.Item 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| timestamp | 时间戳（不可为 null） | String | — | — |
| title | 标题（不可为 null） | String | — | — |
| description | 描述，可为 null | String | — | null |
| type | 节点类型色（不可为 null） | Type | PRIMARY / SUCCESS / WARNING / DANGER / INFO | — |
| icon | 节点图标；设了会放大节点并画白色图标 | AstIcon.Type | 任意 AstIcon.Type | null（画实心圆点） |

## Timeline.Item 构造器

| 构造器 | 说明 |
|--------|------|
| Item(timestamp, title, type) | 无描述、无图标 |
| Item(timestamp, title, description, type) | 有描述、无图标 |
| Item(timestamp, title, type, icon) | 无描述、带图标 |
| Item(timestamp, title, description, type, icon) | 完整（icon 可为 null） |

## Timeline 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| getIcon | 获取该条目的图标（未设置返回 null） | — | AstIcon.Type |
| getItems / getItemCount | 条目读回（W11：防御性快照）/ 条目数 | — | List&lt;Item&gt; / int |

## 条目读回（W11）

`getItems()` 返回条目快照（防御性副本——清外部副本不伤内部）/ `getItemCount()` 条目数。

```java
import org.swelement.ui.AstTimeline;
import java.util.ArrayList;
import java.util.List;

List<AstTimeline.Item> items = new ArrayList<AstTimeline.Item>();
items.add(new AstTimeline.Item("09:00", "开工", AstTimeline.Type.PRIMARY));
items.add(new AstTimeline.Item("10:30", "首件", AstTimeline.Type.SUCCESS));
AstTimeline tl = new AstTimeline(items);
int n = tl.getItemCount();            // → 2
List<AstTimeline.Item> snapshot = tl.getItems();   // → 2 条（防御性快照）
snapshot.clear();                     // 不影响内部（getItemCount() 仍 2）
```

## 点击事件（W6 批次 B）

`addItemClickListener(Consumer<Integer>)` / `removeItemClickListener(...)`：mouseReleased
左键、无拖拽（<4px）且 `hitItem` 命中项带时回调条目序（items 列表下标，与 hover 行命中
同几何）；行间空隙不派发。A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后
静默失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.ui.AstTimeline;
import java.util.Arrays;
import java.util.List;

List<AstTimeline.Item> items = Arrays.asList(
        new AstTimeline.Item("2026-08-01", "项目启动", AstTimeline.Type.PRIMARY),
        new AstTimeline.Item("2026-08-10", "P1 完成", AstTimeline.Type.SUCCESS));
AstTimeline timeline = new AstTimeline(items);
final java.util.function.Consumer<Integer> onItem = new java.util.function.Consumer<Integer>() {
    public void accept(Integer index) {
        System.out.println("命中条目 " + index + "：" + items.get(index).title);
    }
};
timeline.addItemClickListener(onItem);   // onItem 须保持外部引用（A5 弱引用纪律）
```

## 单项更新与清空（W15-T1）

`setItem(int, Item)` 单项替换——只换槽位不整表重建（项高按 token 重算、重绘）；`clearItems()`
全清；`setItems(List)` 契约变化（随 W15 CHANGELOG 声明）：**原「空表 IAE」放开为等效
`clearItems()`（空表容空）**，null / 含 null 元素仍抛 IAE，**构造器仍要求非空起步**。

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setItem | 单项替换（越界抛 IndexOutOfBoundsException，item 为 null 抛 IAE） | int idx, Item item | void |
| clearItems | 清空全部条目（首选高 0，addItem/setItems 可重建） | — | void |
| setItems | 整表替换（**空表容空——契约变化，随 W15 CHANGELOG 声明**；null/含 null 抛 IAE） | List&lt;Item&gt; | void |

```java
import org.swelement.ui.AstTimeline;
import java.util.ArrayList;
import java.util.List;

List<AstTimeline.Item> seed = new ArrayList<AstTimeline.Item>();
seed.add(new AstTimeline.Item("09:00", "站会", AstTimeline.Type.PRIMARY));
seed.add(new AstTimeline.Item("10:30", "评审", AstTimeline.Type.SUCCESS));
seed.add(new AstTimeline.Item("11:45", "发布", AstTimeline.Type.INFO));
AstTimeline tl = new AstTimeline(seed);

tl.setItem(1, new AstTimeline.Item("10:32", "评审通过", AstTimeline.Type.WARNING)); // 单项替换
int n = tl.getItemCount();                       // -> 3（邻项不动）
tl.setItems(new ArrayList<AstTimeline.Item>());  // 空表容空（契约变化）：等效清空，不抛
int empty = tl.getItemCount();                   // -> 0
tl.setItems(seed);                               // 非空恢复原语义
tl.clearItems();                                 // 全清
int cleared = tl.getItemCount();                 // -> 0
