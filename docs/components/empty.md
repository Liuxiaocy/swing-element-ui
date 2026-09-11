# Empty 空状态

用于数据为空、无权限、加载失败等场景的占位展示，通常配合一个操作按钮引导用户下一步。

## 基本用法

最简单的空状态只需一段描述文字，使用内置默认插图。

![基本用法](../screenshots/empty-default.png)

```java
import org.swelement.ui.AstEmpty;

AstEmpty empty = new AstEmpty("暂无数据");
```

## 自定义插图

可以指定一个 `AstIcon` 类型作为插图，或传入任意 `Icon` 作为自定义插图。

![自定义插图](../screenshots/empty-icon.png)

```java
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstIcon;

AstEmpty empty = new AstEmpty("没有找到相关内容");
empty.setIconType(AstIcon.SEARCH);
empty.setIconSize(72);
```

## 带操作按钮

通过 `setAction` 在空状态下方放置一个操作按钮（或任意组件），引导用户刷新、返回等。

![带操作按钮](../screenshots/empty-action.png)

```java
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstIcon;
import org.swelement.ui.AstButton;

AstEmpty empty = new AstEmpty("网络异常，加载失败");
empty.setIconType(AstIcon.WARNING);
empty.setAction(new AstButton("重试", AstButton.PRIMARY, false));
```

## 在表格中使用

`AstTable` 提供 `setEmptyComponent(JComponent)`：数据为 0 行时用空状态组件替换**表体区域**
（表头保留），新增数据、`clearRows()` 或筛选到 0 行时会自动切换回表体；传 `null` 移除。

```java
import org.swelement.ui.AstEmpty;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;

AstTable table = new AstTable(new AstTableColumn[]{
        new AstTableColumn("姓名", 120), new AstTableColumn("城市", 120)});
table.setEmptyComponent(new AstEmpty("暂无数据"));
table.addRow("张三", "北京");   // 有数据 → 表体自动复位
table.clearRows();              // 清空 → 自动切回空状态
```

## 布局行为

图标、描述、操作按钮被视为**一个整体**：既水平居中，也在容器内**垂直居中**。
所以父容器被拉高（例如放进 `BorderLayout.CENTER`）时，内容块保持紧凑并整体居中，
不会出现「图标钉在顶部、文字居中、按钮掉到最底部」。

- `getMaximumSize()` 的纵向上限等于首选高度，放进 `BoxLayout` 也不会被纵向拉伸。
- 用 `setIconType(AstIcon.Type)` 指定插图时，插图边长会被夹紧到 `AstIcon` 的上限 **64px**
  （`iconSize` 的 [24, 160] 区间只对内置默认插图生效）。

## Empty 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| description | 描述文字 | String | — | "暂无数据" |
| image | 自定义插图（优先级最高） | Icon | — | null |
| iconType | 用 AstIcon 类型作为插图 | int | AstIcon.* / AstIcon.Type | -1 |
| iconSize | 插图尺寸（AstIcon 路径上限 64） | int | [24, 160] | 64 |
| action | 操作区组件 | JComponent | — | null |

## Empty 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setDescription | 设置描述文字 | String d | void |
| setImage | 设置自定义插图 | Icon img | void |
| setIconType | 设置 AstIcon 类型插图 | int astIconType | void |
| setIconType | 设置 AstIcon 类型插图（类型安全写法，null 回内置插图） | AstIcon.Type t | void |
| setIconSize | 设置插图尺寸 | int s | void |
| setAction | 设置操作区组件（传 null 移除） | JComponent a | void |
