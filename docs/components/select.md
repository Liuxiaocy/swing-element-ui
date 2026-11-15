# Select 选择器

> 📖 方法级 API 参考：[input-select-tree](../api/input-select-tree.md)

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
| 标签位置 | 换行流式排布；单行（或内容矮于框高）时在选择框内**垂直居中**，多行时自顶向下铺 |
| 标签放不下 | **不折叠**：宽度不足自动**换行多行**显示，全部已选项始终可见（2026-10-04 起替代旧 “+N” 折叠） |
| 选择框高度 | 单行内保持档位高度；**多行随行数自适应增长**（filterable 多选的输入框尾随标签流参与换行） |
| 选中后 | 下拉**保持展开**，可继续勾选；只有**失焦 / 点击组件外部 / Esc** 才收起 |
| 勾选 / 标签 `×`（含筛选中） | 保留浏览滚动位与实时筛选视图：列表不回顶、不跳回全量 |

> 选中导致的高度变化（换行增高/回落）是**良性 resize**：`AstSelect` 在选中前经
> `AnimatedPopup.suppressNextInvokerResizeRelocate` 声明一次性豁免，弹层不因宿主 resize
> 关闭、并重锚到增高后的框正下方。窗口缩放/滚动等上下文变化仍照常关闭。

```java
import org.swelement.ui.AstSelect;

// 多选：全量标签展示，放不下自动换行多行、高度自适应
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

## 多选回显与占位（W12-T3）

`setSelectedValues(Collection<?>)` 按**值集合**回填选中（替换语义：先清空再置命中项，
与 `setFormValue` 同构）；未匹配的 value **忽略不抛**，null / 空集合 = 清空；命中多项全部置入
（匹配按 `Object.equals`，null 值 null 安全匹配）。`getSelectedValues()` 读回选中值列表
（选中序 = options 定义序）。单选模式下命中多项时 `getSelectedValue()` 返回首个。

`setPlaceholder(String)` 为单选**空选择**设置占位文本（textPlaceholder 墨，a11y 与显示区
同源刷新），`getPlaceholder()` 读回显式值或 i18n 回落（「请选择」）。**filterable 单选下
占位不可见**——显示区让位给筛选输入框（占位语义以非 filterable 单选为准）；多选模式
同样不生效（空态维持「已选 N 项」概要）。

```java
import org.swelement.ui.AstSelect;
import java.util.Arrays;

AstSelect ops = new AstSelect(true, false);
ops.addOption(new AstSelect.Option("打磨", "grind"));
ops.addOption(new AstSelect.Option("装配", "assemble"));
ops.addOption(new AstSelect.Option("检测", "inspect"));
ops.setSelectedValues(Arrays.asList("grind", "inspect"));   // 按值回填（替换语义）
java.util.List<Object> picked = ops.getSelectedValues();    // ["grind", "inspect"]
ops.setSelectedValues(null);                                // null = 清空

AstSelect line = new AstSelect(new String[]{"SMT-01", "SMT-02"});
line.setPlaceholder("请选择产线");                           // 单选空选择显示
String ph = line.getPlaceholder();                          // 读回（null 回落 i18n「请选择」）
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

## 键盘操作（W11）

- **闭合态展开键**：聚焦触发框后 **↓ / Enter / Space** 直接展开候选弹层（此前闭合态无键
  响应系审计缺陷，W11-T2 修复；↑ 仍无绑定——闭合态向上无语义）；
- **弹层键位**：↑/↓ 移动激活行、Enter 选中、Esc 关闭、输入过滤（既有，不变）。

## Select 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| addOption | 添加选项 | Option o | void |
| getSelectedValue | 获取选中值（单选） | — | Object |
| setSelectedValue | 设置选中值（单选） | Object value | void |
| setSelectedValues | 按值集合回填（W12-T3）：替换语义（先清空再置命中项，与 setFormValue 同构）；未匹配忽略不抛、null/空集合清空；经统一写点广播选中变化 | Collection&lt;?&gt; values | void |
| getSelectedValues | 选中值列表（W12-T3，选中序 = options 定义序） | — | List&lt;Object&gt; |
| setPlaceholder | 设置占位文本（W12-T3）：单选空选择显示（textPlaceholder 墨）；**filterable 单选不可见**（显示区让位筛选输入框）、多选不生效；null = 回落 i18n「请选择」 | String p | void |
| getPlaceholder | 生效占位文本（W12-T3）：显式值或 i18n 回落——与显示区/a11y 同源 | — | String |
| getSelectedIndex | 获取选中索引 | — | int |
| setSelectedIndex | 设置选中索引 | int i | void |
| getSelected | 获取所有选中项 | — | List\<Option\> |
| clearSelection | 清空选中 | — | void |
| getOptions | 获取所有选项 | — | List\<Option\> |
| getActiveIndex | 键盘激活行索引（数据条目坐标；-1 = 无激活，弹层关闭态复位） | — | int |
| showPopup | 程序化展开弹层（W11 公开；已展开无操作） | — | void |
| hidePopup | 程序化关闭弹层（W11 公开；已关闭无操作） | — | void |
| isPopupVisible | 弹层是否展开（W11 公开） | — | boolean |
| setSize | 尺寸档位（联动输入框高度与多选标签尺寸） | int t（SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL） | void |
| setEnabled | 启用 / 禁用（多选时联动已选标签与其 `×`） | boolean en | void |
| getFormValue | 取值：多选为逗号连接串，单选为单个值 | — | String |
| setFormValue | 回填：多选传逗号分隔串，单选传单个值 | String v | void |


## 高级交互（2026-10-23）

- **全选/反选行**：`setSelectAllEnabled(true)`（仅多选；默认 false）——弹层顶部固定行：未全选点击=选中当前筛选视图全部；已全选点击=清空（SelectionListener 逐值通知）。
- **标签折叠**：`setMaxTagCount(n)`（0=不折叠默认）——超出折叠为 `+N` 标签（点击展开全部，「收起」标签回折叠态）；折叠不改选择与 formValue。

## 远程搜索与创建条目（W2-3 · 2026-10-26）

选项来自服务端（万级物料/客户）时不必一次性灌入：键入（去抖，默认主题 token 200ms，
`setRemoteDebounceMs` 覆盖）→ 后台取数 → 弹层整组展示；无精确匹配可一键创建。

```java
import org.swelement.ui.AstSelect;
import java.util.ArrayList;
import java.util.List;

AstSelect sel = new AstSelect(false, true);
sel.setOptions(new ArrayList<AstSelect.Option>());   // 全量替换（选中保留）
sel.setRemoteOptionsProvider(new AstSelect.RemoteOptionsProvider() {
    public List<AstSelect.Option> fetch(String keyword) throws Exception {
        return new ArrayList<AstSelect.Option>();     // 后台线程执行；null/异常按空结果处理
    }
});
sel.setAllowCreate(true);                            // 键入无精确匹配 → 首行「创建 "xxx"」
```

- **远程模式语义**：键入不本地过滤（服务端口径优先，避免双重过滤截胡模糊结果）；打开弹层即以
  当前输入发起取数；取数中弹层显示「搜索中…」；**选中集不随结果刷新丢失**（标签常驻）；
  快速连打只发最后一次关键词，慢旧响应被世代号作废（不串台）。
- **allowCreate**（本地/远程皆可）：键入文本与选项无 label **严格相等**时首行出现创建行，
  选中即物化为普通选项并选定（标签/表单值是干净文本）；有精确匹配时不出现。
- 线程：provider 在后台线程执行（勿触碰 Swing），回填在 EDT；`dispose()` 终局作废在途。
