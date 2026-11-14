# TreeSelect 树形选择

下拉弹层内嵌树形控件的层级选择组件（部门树 / 分类树 / 区域树）：触发框显示选中路径或占位文案，点击展开弹层，点选树节点后自动收起；可开启弹层顶部搜索框实时过滤。

## 基本用法

用 `Node` 树构造数据（子节点可在构造后继续 `addChild` 追加），点击触发框展开弹层，点选任意层级的节点即完成选择并收起。

```java
import org.swelement.ui.AstTreeSelect;

AstTreeSelect.Node east = new AstTreeSelect.Node("华东区");
AstTreeSelect.Node sh = new AstTreeSelect.Node("上海");
sh.addChild(new AstTreeSelect.Node("浦东"));
sh.addChild(new AstTreeSelect.Node("徐汇"));
east.addChild(sh);
east.addChild(new AstTreeSelect.Node("杭州市"));

AstTreeSelect ts = new AstTreeSelect(east);     // 空树用无参构造 + setTree
ts.setPlaceholder("请选择区域");                 // 默认占位「请选择」（i18n）
```

## 路径读写与表单集成

选中路径用 "/" 连接（含根节点），`setSelectedPath` 自根逐级按 label 匹配；任一段不匹配即清空。组件实现 `FormValueProvider` / `FormInvalidMarker`，可直接加入 `AstForm.addField` 参与校验与取值（表单值 = 选中路径）。

```java
import org.swelement.ui.AstTreeSelect;

AstTreeSelect.Node east = new AstTreeSelect.Node("华东区");
AstTreeSelect.Node sh = new AstTreeSelect.Node("上海");
sh.addChild(new AstTreeSelect.Node("浦东"));
east.addChild(sh);
AstTreeSelect ts = new AstTreeSelect(east);
ts.setSelectedPath("华东区/上海/浦东");          // 按路径设置选中
String path = ts.getSelectedPath();            // "华东区/上海/浦东"（未选为 ""）
AstTreeSelect.Node n = ts.getSelected();       // 选中模型节点（null = 未选）
Object biz = n.data;                           // Node.data 自由业务载荷
ts.setTree(new AstTreeSelect.Node("新树"));     // 替换整棵树（选中实例不在新树中会清空）
ts.clearSelection();                           // 清空，回到占位「请选择」
String form = ts.getFormValue();               // = getSelectedPath()
ts.setFormValue("华东区/上海/浦东");             // = setSelectedPath（null 按清空处理）
ts.setInvalid(true);                           // 校验失败红框（AstForm 自动调用）
```

## 可筛选（filterable）

开启后弹层顶部出现搜索框，键入实时过滤：隐藏不匹配的节点，匹配节点的祖先保持可见且自动展开；无匹配显示「无匹配数据」，清空关键词恢复全树（用户手动展开/折叠状态不受影响）。

```java
AstTreeSelect.Node east = new AstTreeSelect.Node("华东区");
AstTreeSelect.Node sh = new AstTreeSelect.Node("上海");
sh.addChild(new AstTreeSelect.Node("浦东"));
east.addChild(sh);
AstTreeSelect ts = new AstTreeSelect(east);
ts.setFilterable(true);                        // 弹层顶部搜索框实时过滤
boolean f = ts.isFilterable();
```

## 选择监听与尺寸档位

选中路径**实际变化**时触发监听器（清空回调 ""，同值重设不触发）；触发框高 40/32/28 三档，联动弹层内搜索框与树行高。触发框 hover 且有选中时出现 ×，点击清空；Esc / 点击弹层外部收起。

```java
AstTreeSelect.Node root = new AstTreeSelect.Node("华东区");
root.addChild(new AstTreeSelect.Node("上海"));
AstTreeSelect ts = new AstTreeSelect(root);
ts.setSize(AstTreeSelect.SIZE_LARGE);          // 触发框高 40 / 32 / 28（三档）
java.util.function.Consumer<String> onPath = path -> { /* 选中路径变化回调（"/" 连接） */ };   // 强引用持有（弱引用多播）
ts.addSelectionListener(onPath);               // A5 弱引用多播；旧单槽 setSelectionListener 已弃用
```

## 与级联选择器的差异

`AstCascader` 为多列并排面板逐级导航（省→市→区逐列展开，适合层级固定、逐级浏览）；`AstTreeSelect` 为单面板内嵌整棵树（展开/折叠自由，任意层级节点可直接点选，支持关键词过滤，适合部门树 / 分类树等深层级、按名检索的场景）。

## TreeSelect 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| filterable | 弹层顶部搜索框实时过滤 | boolean | — | false |
| placeholder | 占位符文本 | String | — | 「请选择」（i18n） |
| sizeTier | 触发框尺寸档位 | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## 键盘操作（W11）

- **闭合态展开键**：聚焦触发框后 **↓ / Enter / Space** 直接展开树弹层（此前闭合态无键
  响应系审计缺陷，W11-T2 修复）；
- **弹层键位**：↑/↓ 移动、Enter 选中、Esc 关闭、输入过滤（既有，不变；开态 Space/↓ 不
  二次开关弹层）。

## TreeSelect 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstTreeSelect | 创建空树选择器（后续 setTree 装载） | — | 构造器 |
| AstTreeSelect | 创建并装载根节点（null 抛 IAE） | Node root | 构造器 |
| setTree | 替换树数据（选中实例不在新树中清空；null 抛 IAE） | Node root | void |
| getSelected | 选中模型节点（null = 未选） | — | Node |
| getSelectedPath | 选中路径（"根/父/子"，"/" 分隔；未选为 ""） | — | String |
| setSelectedPath | 按路径设置选中（不匹配清空；null 抛 IAE） | String path | void |
| clearSelection | 清空选中，回到占位符 | — | void |
| showPopup | 程序化展开弹层（W11 公开；已展开无操作） | — | void |
| hidePopup | 程序化关闭弹层（W11 公开；已关闭无操作） | — | void |
| isPopupVisible | 弹层是否展开（W11 公开） | — | boolean |
| setFilterable | 开启/关闭弹层搜索框实时过滤 | boolean filterable | void |
| isFilterable | 是否开启筛选 | — | boolean |
| setPlaceholder | 设置占位符（null 抛 IAE） | String s | void |
| addSelectionListener / removeSelectionListener | 注册 / 注销选中路径变化监听（A5 弱引用多播，注册序触发；路径实际变化才回调，同值守卫同旧口径；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） | Consumer&lt;String&gt; l | void |
| setSelectionListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addSelectionListener / removeSelectionListener | Consumer&lt;String&gt; l | void |
| getFormValue | 表单值 = getSelectedPath | — | String |
| setFormValue | 表单回填 = setSelectedPath（null 按清空） | String v | void |
| setInvalid | 校验失败红框 | boolean inv | void |
| setSize | 尺寸档位（触发框高 40/32/28） | int tier | void |

## Node 节点模型

| 字段/方法 | 说明 | 类型 |
|------|------|------|
| label | 节点显示文本（构造必填，null 抛 IAE） | String |
| children | 子节点列表（可后续 addChild 追加） | List&lt;Node&gt; |
| data | 自由业务载荷（组件不解释） | Object |
| addChild | 追加子节点（null 抛 IAE） | void |
| hasChildren | 是否有子节点 | boolean |
