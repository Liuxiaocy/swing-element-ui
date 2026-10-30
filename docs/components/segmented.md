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

## 方法

| 方法 | 说明 |
|---|---|
| `addItem(String)` / `addItem(AstIcon)` / `addItem(String, AstIcon)` | 添加段（链式返回 this） |
| `getItemCount()` | 段数量 |
| `setSelectedIndex(int)` / `getSelectedIndex()` | 选中段读写（-1 = 无选中） |
| `addSelectionListener(IntConsumer)` / `removeSelectionListener(IntConsumer)` | 选中变化回调（null 监听器抛 IAE） |
| `setSize(int)` / `setSize(SizeTier)` / `getSizeTier()` | 尺寸档位（非法档抛 IAE） |
| `setEnabled(boolean)` | 禁用态（不响应鼠标/键盘） |

自检：`java -ea -cp out org.swelement.ui.AstSegmented`
