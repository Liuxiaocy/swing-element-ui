# Select 选择器

当选项过多时，使用下拉菜单展示并选择内容。

## 基本用法

基础的单选下拉框。

![基本用法](../screenshots/select-default.png)

```java
import org.swelement.ui.AstSelect;

// 创建单选下拉框
AstSelect select = new AstSelect(new String[]{"黄金糕", "双皮奶", "蚵仔煎", "龙须面"});

// 获取选中值
Object value = select.getSelectedValue();
```

## 多选模式

支持多选的下拉框。**已选项以 `AstTag` 标签展示**（INFO 类型 + light 效果），标签尺寸随 Select 档位联动。

![多选模式](../screenshots/select-multiple.png)

```java
import org.swelement.ui.AstSelect;

// 创建多选下拉框
AstSelect multiSelect = new AstSelect(true, false);
multiSelect.addOption(new AstSelect.Option("黄金糕", "gold"));
multiSelect.addOption(new AstSelect.Option("双皮奶", "milk"));
multiSelect.addOption(new AstSelect.Option("蚵仔煎", "oyster"));

// 多选取值：逗号连接；批量回填同样用逗号分隔的字符串
multiSelect.setFormValue("gold,milk");
String value = multiSelect.getFormValue();        // "gold,milk"
// 注意：java.awt.* 会遮蔽 java.util.List，故此处写全限定名
java.util.List<AstSelect.Option> picked = multiSelect.getSelected();
```

### 标签交互

点按位置决定行为，无需额外配置：

| 点按区域 | 行为 |
|----------|------|
| 标签上的 `×` | 只移除该选项，不展开下拉（带 200ms 收起动画） |
| 标签其他区域 | 展开 / 收起下拉 |

Select 被 `setEnabled(false)` 时，已选项标签同步灰化且 `×` 不可点。

```java
// 多选 + 可搜索：输入过滤，勾选后落成标签
AstSelect stack = new AstSelect(true, true);
for (String s : new String[]{"Java", "Swing", "Maven"}) {
    stack.addOption(new AstSelect.Option(s, s.toLowerCase()));
}
stack.setSize(AstSelect.SIZE_LARGE);   // LARGE 档用更大的标签
```

### 多选的展示与收起规则

| 行为 | 规则 |
|------|------|
| 标签位置 | 单行排布、在选择框内**垂直居中**，不贴顶 |
| 标签放不下 | 折叠为末尾的 **“+N”** 指示标签（纯展示、不可关闭），让用户知道还有多少项没显示 |
| 选择框高度 | **恒为当前尺寸档位高度**，不随已选数量变化 |
| 选中后 | 下拉**保持展开**，可继续勾选；只有**失焦 / 点击组件外部 / Esc** 才收起 |
| 勾选 / 标签 `×`（含筛选中） | 保留浏览滚动位与实时筛选视图：列表不回顶、不跳回全量 |

> 高度恒定是硬约束：`AnimatedPopup` 挂了「宿主 resize 即关闭」监听，若首次选中让选择框变高，
> 刚打开的下拉会被自己关掉（表现为「空选择时第一次选择自动收起，之后又不收起」）。

```java
import org.swelement.ui.AstSelect;

// 多选：选满一屏也只占一行，放不下的折叠成 “+N”
AstSelect multi = new AstSelect(true, false);
for (int i = 0; i < 12; i++) multi.addOption(new AstSelect.Option("选项" + i, "v" + i));
multi.setFormValue("v0,v1,v2,v3,v4,v5,v6,v7,v8,v9,v10,v11");
```

## 可搜索

支持输入搜索的下拉框。**键入实时过滤**：弹层展开时输入即过滤（同步生效，无需重开下拉），并自动回到列表顶部；无匹配时显示“无匹配数据”。

![可搜索](../screenshots/select-filterable.png)

```java
import org.swelement.ui.AstSelect;

// 创建可搜索下拉框
AstSelect filterSelect = new AstSelect(false, true);
filterSelect.addOption(new AstSelect.Option("黄金糕", "gold"));
filterSelect.addOption(new AstSelect.Option("双皮奶", "milk"));
filterSelect.addOption(new AstSelect.Option("蚵仔煎", "oyster"));
```

## 键盘导航（弹层展开时）

弹层展开后即可用键盘操作：↑/↓ 移动**激活行**（带 hover 同款高亮底），Enter 选择/勾选。激活索引在**数据条目坐标**上循环移动，与实时筛选、鼠标点击完全共存；**弹层未开时方向键绑定不存在**——组件不劫持方向键（父容器滚动等行为不受影响）。

| 按键 | 行为（仅弹层展开时生效） |
|------|------|
| ↑ / ↓ | 激活行循环移动（首项 ↑ 绕到末项、末项 ↓ 绕回首项），跳过分组标题；激活行越出可视区自动滚动入窗（顶部越出行顶对齐、底部越出行底对齐） |
| Enter | 单选：选中激活项并收起弹层；多选：翻转激活项勾选，弹层保持、滚动位保留 |
| Esc | 收起弹层（既有行为） |

| 交互 | 规则 |
|------|------|
| 打开弹层 | 激活恢复到当前选中项（可见时），否则首个可选条目 |
| 键入筛选 | 激活行重置为首个匹配项，Enter 即选首项 |
| 鼠标共存 | 点击任意可见行选择该行；鼠标 hover 与键盘激活用同一派生底色，重叠无视觉差 |
| 禁用项 | 激活可落在禁用行（视觉不淡染），Enter 无效果 |
| 激活探针 | `getActiveIndex()` 返回激活行索引（数据条目坐标，-1 = 无激活；弹层关闭态复位） |

```java
import org.swelement.ui.AstSelect;

AstSelect kbd = new AstSelect(false, true);
kbd.addOption(new AstSelect.Option("黄金糕", "gold"));
kbd.addOption(new AstSelect.Option("双皮奶", "milk"));

// 激活行探针（entries 坐标；-1 = 无激活，弹层关闭态复位）
int active = kbd.getActiveIndex();
```

> V1 边界：Tab 循环导航、首字符 type-ahead 跳转、关闭弹层快捷键变更、无障碍 live region 播报仍属 V2+（Esc 收起为既有行为）。

## 大数据量性能（弹层窗口化）

Select 弹层采用**虚拟行渲染（窗口化）**：无论选项多少，弹层里只实例化「可视区 ± 一行缓冲」内的选项行（子组件数恒 ≤ 12，结构性自检断言），打开 / 筛选 / 滚动的成本只与可见行数相关——1 万选项的下拉打开、键入筛选均在**个位数毫秒**量级（探针前后对照见 [ui-large.md §8](../benchmarks/ui-large.md)）。

| 行为 | 规则 |
|------|------|
| 打开 / 筛选 | 数据段一次 O(n) 过滤扫描（零组件创建）+ 仅可视窗口实例化，重建即回到列表顶部 |
| 滚动 | 滚动按需换窗：进入视口 ± 一行缓冲的条目才实例化，越窗行自动回收 |
| 分组 / 空态 | 组标题与选项行同机制按窗口实例化；“无匹配数据”空态为直接放置的单行提示 |
| V1 边界 | 键盘导航（↑↓ 循环 / Enter 选择，见「键盘导航」节）已入 V1；type-ahead / Tab 导航仍属 V2+；每窗重建组件、不做池化复用（万级档实测可承受） |

## 分组

选项分组展示。

![分组](../screenshots/select-group.png)

```java
import org.swelement.ui.AstSelect;

// 创建分组下拉框
AstSelect groupSelect = new AstSelect(false, false);
groupSelect.addOption(new AstSelect.Option("黄金糕", "gold", "热门城市", false));
groupSelect.addOption(new AstSelect.Option("双皮奶", "milk", "热门城市", false));
groupSelect.addOption(new AstSelect.Option("北京", "beijing", "城市名", false));
groupSelect.addOption(new AstSelect.Option("上海", "shanghai", "城市名", false));
```

## Select 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| multiple | 是否多选 | boolean | — | false |
| filterable | 是否可搜索 | boolean | — | false |

## AstSelect.Option 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| label | 选项显示文字 | String | — | — |
| value | 选项值 | Object | — | — |
| group | 分组名称 | String | — | null |
| disabled | 是否禁用 | boolean | — | false |

## Select 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| addOption | 添加选项 | Option o | void |
| getSelectedValue | 获取选中值（单选） | — | Object |
| setSelectedValue | 设置选中值（单选） | Object value | void |
| getSelectedIndex | 获取选中索引 | — | int |
| setSelectedIndex | 设置选中索引 | int i | void |
| getSelected | 获取所有选中项 | — | List\<Option\> |
| clearSelection | 清空选中 | — | void |
| getOptions | 获取所有选项 | — | List\<Option\> |
| getActiveIndex | 键盘激活行索引（数据条目坐标；-1 = 无激活，弹层关闭态复位） | — | int |
| setSize | 尺寸档位（联动输入框高度与多选标签尺寸） | int t（SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL） | void |
| setEnabled | 启用 / 禁用（多选时联动已选标签与其 `×`） | boolean en | void |
| getFormValue | 取值：多选为逗号连接串，单选为单个值 | — | String |
| setFormValue | 回填：多选传逗号分隔串，单选传单个值 | String v | void |
