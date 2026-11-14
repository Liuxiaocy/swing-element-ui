# Segmented 分段控制器

横向单选分段容器：选中段下沉深色底，未选中段透明，整体胶囊圆角。

## 基本用法

```java
import org.swelement.ui.AstSegmented;

AstSegmented seg = new AstSegmented();
seg.addItem("日").addItem("周").addItem("月");
seg.setSelectedIndex(0);

// 选中变化回调（参数为段下标，EDT 上执行）
seg.addSelectionListener(i -> System.out.println("选中 " + i));
```

## 图标段

```java
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstSegmented;

AstSegmented seg = new AstSegmented();
seg.addItem(new AstIcon(AstIcon.SETTING));        // 纯图标段
seg.addItem("编辑", new AstIcon(AstIcon.EDIT));   // 文字 + 图标段（两者至少其一，同 null 抛 IAE）
```

## 尺寸档位

```java
import org.swelement.ui.AstSegmented;

AstSegmented seg = new AstSegmented();
seg.addItem("列表").addItem("卡片");
seg.setSize(AstSegmented.SIZE_LARGE);    // 高 40
seg.setSize(AstSegmented.SIZE_SMALL);    // 高 28（默认档 SIZE_DEFAULT 高 32）
```

## 交互

- 鼠标按下即选中；悬停未选中段淡灰底（hover 动画可中断续接）；
- 键盘 ← / → 切换选中段（两端钳制），Space / Enter 重发当前选中；
- 选中底在段间滑动过渡（220ms，可中断续接），选中段文字色经对比度矩阵验证。

## Segmented 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| 段（addItem） | 文字段 / 图标段 / 文字 + 图标段 | String / AstIcon | 至少其一非 null | 无段 |
| selectedIndex | 选中段下标（越界忽略；同值不重复通知） | int | -1 .. count-1 | -1 |
| size | 尺寸档位（高度 40 / 32 / 28） | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## 运行时段变更（W10）

`removeItem` / `clearItems` / `setItems` 运行时变更段序列。选中钳制（**程序性复位，
不发** selection 事件——与用户选择可区分，监听方按需主动读 `getSelectedIndex()`）：
删选中之前的段 → 选中随位移减一；删选中本身 → 钳到剩余末位；删至空 → -1。
选中底滑动带直接吸附新几何（结构复位非用户切换，不播滑动动画）。
`setItems` = `clearItems()` + 逐 `addItem(String)`，选中复位 -1；数组为 null 抛 IAE
（null 元素在 addItem 处 IAE；空数组 = 仅清空）。

```java
import org.swelement.ui.AstSegmented;

AstSegmented seg = new AstSegmented();
seg.addItem("日").addItem("周").addItem("月");
seg.setSelectedIndex(1);              // 选中「周」
seg.removeItem(1);                    // 删选中段：钳到剩余末位（这里 = 1，即「月」）
int sel = seg.getSelectedIndex();     // → 1（程序性复位，不发 selection 事件）
seg.setItems("早", "中", "晚");        // 批量替换：选中复位 -1
int n = seg.getItemCount();           // → 3
```

## 方法

| 方法 | 说明 |
|---|---|
| `addItem(String)` / `addItem(AstIcon)` / `addItem(String, AstIcon)` | 添加段（链式返回 this） |
| `removeItem(int)` | 移除段（W10：选中钳制——删前位移减一、删中钳剩余末位、删空 -1；程序性复位不发 selection 事件；越界抛 IndexOutOfBoundsException） |
| `clearItems()` | 清空全部段（W10：选中复位 -1，不发事件） |
| `setItems(String...)` | 批量替换段＝clearItems + 逐 addItem（W10：选中复位 -1；null 数组抛 IAE） |
| `getItemCount()` | 段数量 |
| `setSelectedIndex(int)` / `getSelectedIndex()` | 选中段读写（-1 = 无选中） |
| `addSelectionListener(IntConsumer)` / `removeSelectionListener(IntConsumer)` | 选中变化回调（null 监听器抛 IAE） |
| `setSize(int)` / `setSize(SizeTier)` / `getSizeTier()` | 尺寸档位（非法档抛 IAE） |
| `setEnabled(boolean)` | 禁用态（不响应鼠标/键盘） |

自检：`java -ea -cp out org.swelement.ui.AstSegmented`
