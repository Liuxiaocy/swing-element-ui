# Transfer 穿梭框

双列多选转移组件：左列为可选数据，右列为已选数据，中间「→ / ←」按钮转移勾选项，支持搜索过滤与文案自定义。

## 基本用法

用 `Item`（key 唯一标识 + label 显示文本）构造数据列表，勾选后点按钮转移。

```java
import org.swelement.ui.AstTransfer;
import java.util.function.Consumer;

java.util.List<AstTransfer.Item> data = new java.util.ArrayList<AstTransfer.Item>();
data.add(new AstTransfer.Item("1", "选项一"));
data.add(new AstTransfer.Item("2", "选项二"));
data.add(new AstTransfer.Item("3", "选项三"));

AstTransfer transfer = new AstTransfer(data);
Consumer<java.util.List<AstTransfer.Item>> onTransfer =
        selected -> { /* 转移完成后处理 */ };   // 强引用持有（弱引用多播）
transfer.addChangeListener(onTransfer);       // A5 弱引用多播；旧单槽 setChangeListener 已弃用
```

## 预选与取值

`setSelectedKeys` 替换式预设已选项（无效 key 忽略并触发回调）；`getSelected` / `getSelectedKeys` 按添加顺序返回右列数据。

```java
java.util.List<AstTransfer.Item> data = new java.util.ArrayList<AstTransfer.Item>();
data.add(new AstTransfer.Item("1", "选项一"));
data.add(new AstTransfer.Item("2", "选项二"));
AstTransfer transfer = new AstTransfer(data);
transfer.setSelectedKeys(java.util.Arrays.asList("1", "2"));
java.util.List<AstTransfer.Item> selected = transfer.getSelected();   // 右列已选项
java.util.List<String> keys = transfer.getSelectedKeys();             // ["1", "2"]
```

## 搜索过滤

开启后左右面板标题下方出现搜索框，回车按包含文本过滤对应列表（不区分大小写）。

```java
AstTransfer transfer = new AstTransfer(
        java.util.Arrays.asList(new AstTransfer.Item("a", "选项甲"), new AstTransfer.Item("b", "选项乙")));
transfer.setFilterable(true);
boolean filterable = transfer.isFilterable();
```

## 文案自定义与尺寸

左右面板标题、转移按钮文案、空列表提示均可自定义；按钮宽度随文案自适应不被截断。列表最多显示 8 行，空列表居中显示空态提示。

```java
AstTransfer transfer = new AstTransfer(
        java.util.Arrays.asList(new AstTransfer.Item("a", "选项甲"), new AstTransfer.Item("b", "选项乙")));
transfer.setTitles("待选设备", "已选设备");
transfer.setButtonTexts("加入", "移除");
transfer.setEmptyText("暂无数据");
transfer.setSize(AstTransfer.SIZE_SMALL);   // 行高 32 / 28 / 28（三档）
```

## Transfer 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| filterable | 是否显示搜索过滤框 | boolean | — | false |
| sizeTier | 尺寸档位（列表行高 32 / 28 / 28） | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## Transfer 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstTransfer | 构造穿梭框（items 为 null 或含 null 项抛 IAE） | List&lt;Item&gt; items | 构造器 |
| addChangeListener / removeChangeListener | 注册 / 注销转移变化监听（A5 弱引用多播，注册序触发；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） | Consumer&lt;List&lt;Item&gt;&gt; l | void |
| setChangeListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addChangeListener / removeChangeListener | Consumer&lt;List&lt;Item&gt;&gt; l | void |
| setFilterable / isFilterable | 开关搜索过滤 / 查询 | boolean f / — | void / boolean |
| setSelectedKeys | 替换式预设已选项（无效 key 忽略） | Collection&lt;String&gt; keys | void |
| getSelected | 当前已选项列表（按添加顺序） | — | List&lt;Item&gt; |
| getSelectedKeys | 当前已选项 key 列表 | — | List&lt;String&gt; |
| setTitles / getTitles | 自定义左右面板标题 | String left, String right / — | void / String[] |
| setButtonTexts / getButtonTexts | 自定义转移按钮文案（宽度自适应） | String toRight, String toLeft / — | void / String[] |
| setEmptyText / getEmptyText | 空列表提示文案（空串不显示） | String t / — | void / String |
| setSize | 尺寸档位（int 或 SizeTier 枚举，越界抛 IAE） | int tier 或 SizeTier tier | void |
| centerColumnWidth | 中列（按钮列）所需宽度 | — | int |

数据项模型 `AstTransfer.Item`：`Item(String key, String label)`（key / label 均不可为 null），公开终态字段 `key`、`label`。


## 高级交互（2026-10-23）

- **面板全选头**：`setSelectAllEnabled(true)`（默认 false）——两面板标题栏三态全选框（无选/半选/全选）：点击全选/清空**当前可见项**（与搜索过滤共存，过滤时只作用于过滤结果）。

## 程序灌入 setData（W7 批次 B）

`setData(List<Item> items)` 程序灌入新数据集（异步取数回灌 / 远端刷新）：

- 整体替换备选集合并重建两端列表模型；校验与构造装配**同源**（null 列表 / null 项 /
  重复 key 抛 IAE；**先装配后替换**——校验失败时旧数据原样保持，不半灌）；
- 程序灌入 ≠ 用户操作：已选（右侧）、左右临时勾选一并清空，**不触发** changeListener
  （与 AndonBoard.addCall 同口径——数据装载不冒充用户选择）；过滤条件保留（按既有
  过滤重放）。

```java
import java.util.Arrays;
import java.util.List;
import org.swelement.ui.AstTransfer;

AstTransfer tr = new AstTransfer(Arrays.<AstTransfer.Item>asList(
        new AstTransfer.Item("k0", "需求评审"), new AstTransfer.Item("k1", "接口联调")));
List<AstTransfer.Item> fresh = Arrays.<AstTransfer.Item>asList(
        new AstTransfer.Item("n0", "JOB-2601"), new AstTransfer.Item("n1", "JOB-2602"));
tr.setData(fresh);   // 原子替换：已选/勾选清空，change 回调不触发
```

## 勾选回显与 move 解封（W14-T3）

`moveToRight()` / `moveToLeft()` 公开编程穿梭（此前私有 moveRight/moveLeft 改名解封，实现体零改动）——与界面按钮**同一实现同一通路**（勾选集非空时移动并派发 change；无勾选 no-op 不刷新不派发）。`setCheckedKeys(Collection<String>)` 预置左端勾选：按 key 命中回显勾选 + 标题栏三态 INDETERMINATE（部分勾选）；**`getSelectedKeys()` 保持空、change 不触发**（≠ `setSelectedKeys` 的右端内容预设且派发——勾选是「待穿梭」暂存态）；重复设置覆盖（先清后设）；无效 key 忽略；null 抛 IAE（同 setSelectedKeys 口径）；已选端 key 落 rightChecked。

```java
import java.util.Arrays;
import org.swelement.ui.AstTransfer;

AstTransfer tr = new AstTransfer(Arrays.asList(
        new AstTransfer.Item("k0", "需求评审"), new AstTransfer.Item("k1", "接口联调"),
        new AstTransfer.Item("k2", "代码评审")));
tr.setCheckedKeys(Arrays.asList("k0", "k2"));   // 预置勾选：标题栏三态；getSelectedKeys() 仍为空、change 不触发
tr.moveToRight();                               // 勾选项右移（与按钮同一通路，change 照常派发；左勾选清空）
tr.setCheckedKeys(Arrays.asList("k0", "k2"));   // 移回前先勾选右端项（move 不携带勾选态——右移后右端无勾选）
tr.moveToLeft();                                // 右端勾选项移回（无勾选时 no-op 不派发）
```
