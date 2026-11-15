# Cascader 级联选择器

N 级层级选择组件（省→市→区、车间→产线→工位）：点击触发框弹出多列并排的选项面板，点击选中项驱动下一列展开。

## 基本用法

用 `Option` 树构造选项（子选项须在构造前挂好，无懒加载），指定最大层级数。

```java
import org.swelement.ui.AstCascader;

AstCascader.Option gd = new AstCascader.Option("广东");
AstCascader.Option gz = new AstCascader.Option("广州");
gz.addChild(new AstCascader.Option("天河区"));
gz.addChild(new AstCascader.Option("越秀区"));
gd.addChild(gz);
gd.addChild(new AstCascader.Option("深圳"));

AstCascader cascader = new AstCascader(java.util.Arrays.asList(gd), 3);  // levels >= 1
cascader.setPlaceholder("请选择城市");
java.util.function.Consumer<java.util.List<String>> onPath =
        path -> { /* 处理选中路径 */ };   // 强引用持有（弱引用多播）
cascader.addSelectionListener(onPath);   // A5 弱引用多播；旧单槽 setSelectionListener 已弃用
```

## 单选与路径读取

逐级点击到叶子（或到达最大层级）完成选择：触发框显示用 `" / "` 连接的路径，弹层自动关闭；中间层节点可逐级导航，`levels` 之后的层级按叶子处理不再展开。

```java
AstCascader cascader = new AstCascader(
        java.util.Arrays.asList(new AstCascader.Option("全部")), 1);
java.util.function.Consumer<java.util.List<String>> onSel = path -> { /* ... */ };   // 强引用持有（弱引用多播）
cascader.addSelectionListener(onSel);

java.util.List<String> path = cascader.getSelectedPath();  // 选中后如 ["广东", "广州", "天河区"]
String value = cascader.getFormValue();                    // "广东 / 广州 / 天河区"
cascader.clear();                                          // 清空选中，回到占位符
```

## 多选（叶级勾选）

`setMultiple(true)` 开启多选：叶子行首出现勾选框，父节点点击仅导航展开；勾选后弹层保持打开，可连续勾选多项。触发框显示 pill 标签，放不下的折叠为 `+N`。切换模式与 `clear()` 均清空全部勾选。

```java
AstCascader cascader = new AstCascader(
        java.util.Arrays.asList(new AstCascader.Option("全部")), 1);
cascader.setMultiple(true);
java.util.List<java.util.List<String>> paths = cascader.getSelectedPaths();  // 每条勾选叶一条完整路径
boolean multi = cascader.isMultiple();
```

## 弹层控制与表单集成

弹层列宽 160px、行高 32px、单列超过 8 行出滚动条；展开新列时弹层自动撑宽并重新定位，点击弹层外部自动关闭。组件实现 `FormValueProvider` / `FormInvalidMarker`，可直接加入 `AstForm.addField` 参与校验、取值与回填（多选取值为路径用 `/` 连接、路径间用 `,` 分隔；A2 起 `setFormValue` 真回填，见下文「编辑回填」）。

```java
AstCascader cascader = new AstCascader(
        java.util.Arrays.asList(new AstCascader.Option("全部")), 1);
cascader.setSize(AstCascader.SIZE_LARGE);   // 触发框高 40 / 32 / 28（三档）
cascader.setInvalid(true);                  // 校验失败红框（AstForm 自动调用）
cascader.showCascader();                    // 程序化展开（与点击触发框同路径）
boolean open = cascader.isOpen();
cascader.toggle();                          // 开 ↔ 关
cascader.hideCascader();                    // 收起
```

## Cascader 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| multiple | 是否多选（叶级勾选，切换时清空选中） | boolean | — | false |
| placeholder | 占位符文本 | String | — | 「请选择」（i18n） |
| sizeTier | 触发框尺寸档位 | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## Cascader 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| AstCascader | 构造级联选择器（null / 含 null 项 / levels &lt; 1 抛 IAE；**空列表允许**——W12-T3 契约变化：进入「异步模式」空面板，setOptions 灌入后可用） | List&lt;Option&gt; options, int levels | 构造器 |
| addSelectionListener / removeSelectionListener | 注册 / 注销选择监听（A5 弱引用多播，注册序触发；单选叶完成 / 多选勾选 ON 时触发，参数为完整路径；仅用户交互路径回调，程序写值不广播——A2 口径不变；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） | Consumer&lt;List&lt;String&gt;&gt; l | void |
| setSelectionListener | **已弃用**（A5 单槽遗留口，二次注册覆盖）——改用 addSelectionListener / removeSelectionListener | Consumer&lt;List&lt;String&gt;&gt; l | void |
| getSelectedPath | 当前选中路径标签（多选返回首条勾选路径；未选为空表） | — | List&lt;String&gt; |
| getSelectedPaths | 全部选中路径（多选每条勾选叶一条完整路径，树先序；W12-T3 checkStrictly 下父级勾选同样入路径——父子各自独立） | — | List&lt;List&lt;String&gt;&gt; |
| getSelectedValues | 选中值列表（W12-T3 值通道）：单选路径末级 value / 多选每条勾选一条（树先序）；null 值按 label 兜底 | — | List&lt;Object&gt; |
| getCheckedOptions | 选中 Option 对象列表（W12-T3 对象通道）：单选路径末级 / 多选勾选集（树内同实例；checkStrictly 父级勾选在列） | — | List&lt;Option&gt; |
| setOptions | 全量替换根选项（W12-T3 异步模式配套）：防御拷贝 + 重装配，**清空既有选中/勾选状态**，不广播 selectionListener；null / 含 null 项抛 IAE | List&lt;Option&gt; options | void |
| setMultiple / isMultiple | 切换多选（清空当前选中）/ 查询多选 | boolean multiple / — | void / boolean |
| setCheckStrictly / isCheckStrictly | 任意级可选开关（W12-T3）：true = 父子勾选互不联动、父级可勾（仅多选生效）；false 清理父级勾选残留 | boolean strictly / — | void / boolean |
| clear | 清空选中 / 勾选，触发框回占位符 | — | void |
| showCascader / hideCascader / toggle | 展开 / 收起 / 开关弹层（A2：禁用时 showCascader / toggle 无操作） | — | void |
| isOpen | 弹层是否打开 | — | boolean |
| setPlaceholder | 设置占位符（null 抛 IAE） | String s | void |
| getFormValue | 表单取值（单选 `" / "` 连接；多选 `,` 分隔） | — | String |
| setFormValue | 表单值写回（A2 起真回填：getFormValue 逆函数、替换语义；空串 / null 清空，全未命中 → 空；不广播 selectionListener；标签含 `/` `,` 或首尾空白时改用 setSelectedPath(s)） | String v | void |
| setSelectedPath | 单选回填（A2）：标签路径从根逐级 equals，整条命中才选中并返回 true；未命中返回 false、状态不变；不广播 selectionListener；null / 多选模式抛 IAE | List&lt;String&gt; labels | boolean |
| setSelectedPaths | 多选回填（A2）：替换语义（先清空再置命中项），逐条匹配到叶级、null 路径跳过；至少命中一条返回 true；不广播 selectionListener；null / 单选模式抛 IAE | List&lt;List&lt;String&gt;&gt; paths | boolean |
| setEnabled | 启用 / 禁用（A2：级联触发框；禁用时点击与 showCascader / toggle 不弹出，开着的弹层立即收起；值设置不受影响） | boolean enabled | void |
| setInvalid | 校验失败红框开关 | boolean inv | void |
| setSize | 尺寸档位（int 或 SizeTier 枚举，越界抛 IAE） | int t 或 SizeTier tier | void |

选项模型 `AstCascader.Option`：`Option(String label)`（值即 label）/ `Option(String label, Object value)`（W12-T3 值通道，null 值允许 = 值即 label——值通道按 label 兜底）、公开终态字段 `label` / `value`、`setDisabled(boolean)` / `isDisabled()`（W12-T3 单项禁用）、`addChild(Option)`、`getChildren()`、`hasChildren()`。

## 值通道与单项禁用（W12-T3）

`Option(label, value)` 带值构造后，选中/勾选结果可经**值通道**与**对象通道**读回：

- `getSelectedValues()`：选中值列表——单选为路径末级 Option 的 value（null 允许 = 值即
  label，按 label 兜底）；多选为每条勾选项一条（树先序，与 `getSelectedPaths()` 同序）；
- `getCheckedOptions()`：选中 Option 对象列表（树内同实例）——单选为路径末级、多选为勾选集
  （checkStrictly 下父级勾选同样在列——父子各自独立）；
- `Option.setDisabled(true)`：该项不可选（面板点击 / 键盘 Enter / → 均拦截、hover 不高亮），
  就地置位无需实例替换；禁用项仍可被程序回填（`setSelectedPath(s)`）置为选中（表单只读回填
  场景）；多选面板禁用行的勾选框与文字同走禁用墨（W12-T6 抛光——AstCheckbox 禁用视觉同语言）。

```java
import org.swelement.ui.AstCascader;

AstCascader.Option east = new AstCascader.Option("华东区", "EAST");
AstCascader.Option sh = new AstCascader.Option("上海", "SH");
AstCascader.Option pd = new AstCascader.Option("浦东", "PUDONG");
pd.setDisabled(true);                        // 单项禁用：面板点击/键盘均拦截
sh.addChild(pd);
sh.addChild(new AstCascader.Option("徐汇", "XUHUI"));
east.addChild(sh);

AstCascader cascader = new AstCascader(java.util.Arrays.asList(east), 3);
cascader.setMultiple(true);
// 勾选「上海/徐汇」后：
java.util.List<Object> values = cascader.getSelectedValues();    // ["XUHUI"]
java.util.List<AstCascader.Option> opts = cascader.getCheckedOptions();  // [徐汇 Option 实例]
```

## checkStrictly 任意级可选（W12-T3）

`setCheckStrictly(true)`（仅多选勾选模式生效）：**任意级可选、父子勾选互不联动**——面板点击
父级 = 勾选该项并展开下一列（非严格下父级仅导航）、键盘 Enter 父级同面板勾选、勾选父级照常
触发 selectionListener；勾选父级不自动勾选子级，勾选子级也不影响父级。切换回 false 时清理
父级勾选残留（勾选集不变量：非严格模式全为叶级）；弹层开着时立即重建列。单选模式无父子联动
概念（设置保留但无效果）。

```java
import org.swelement.ui.AstCascader;

AstCascader cascader = new AstCascader(java.util.Arrays.asList(
        new AstCascader.Option("广东", "GD")), 3);
cascader.setMultiple(true);
cascader.setCheckStrictly(true);             // 任意级可选、父子不联动
boolean strictly = cascader.isCheckStrictly();
cascader.setCheckStrictly(false);            // 关闭并清理父级勾选残留
```

## 空构造异步模式（W12-T3 契约变化）

**构造契约变化（随 CHANGELOG 声明）**：`options` 传**空列表**不再抛 `IllegalArgumentException`，
进入「异步模式」——无选项空面板（可展开），供选项异步加载场景；`setOptions(List)` 全量替换
根选项（防御拷贝 + 重装配）后可用。**灌入清空既有选中/勾选状态**（旧树 Option 引用不再属于
新选项集），程序写值语义不广播 selectionListener；弹层开着时立即重建列并重算尺寸。
null / 含 null 项仍抛 IAE（与构造同口径）。

```java
import java.util.ArrayList;
import java.util.Arrays;
import org.swelement.ui.AstCascader;

// 契约变化：空列表构造合法（异步模式），此前抛 IllegalArgumentException
AstCascader async = new AstCascader(new ArrayList<AstCascader.Option>(), 3);
async.showCascader();                        // 空面板可展开
// 异步取数完成后灌入（清空既有选中/勾选状态）：
async.setOptions(Arrays.asList(new AstCascader.Option("广东", "GD")));
async.setOptions(null);                      // 仍抛 IAE（与构造同口径）
```

## 弹层键盘（W3-3b · 2026-10-26）

↑/↓ 移动当前列激活行（clamp 不环绕）；→ 展开有子项（进列、游标归零）或直接选定叶子；
← 回上一级（游标回位该级路径项）；Enter = 激活项点击（有子展开、叶子选定——单值收起、
多选勾选，走既有路径回调）。Esc 关闭（AnimatedPopup 全局栈）。键位随弹层装卸
（关闭即摘、游标清空）；激活行画 focusRing 内缩环（focus-visible 同视觉语言）。

## 编辑回填（setSelectedPath(s) / setFormValue · A2 · 2026-11-08）

编辑表单回显已保存的值。三个入口均**程序写值不广播** `selectionListener`、禁用状态下照常可用：

| 入口 | 模式 | 语义 |
|---|---|---|
| `setSelectedPath(List<String> labels)` → boolean | 单选 | 从根逐级按标签 `equals` 精确匹配；**整条命中**才选中并返回 true；任一级未命中 / 空路径 → 返回 false、**状态不变**。**接受父级路径**（末级带子项也整条选中）——交互不可达态（弹层点父级只展开下一列、选中仅达叶级），多选侧叶级强制，不对称为已知语义 |
| `setSelectedPaths(List<List<String>> paths)` → boolean | 多选 | **替换语义**：先清空现勾选再置命中项；逐条匹配到叶级（末级仍有子项的父级路径视为未命中，与「仅叶可勾」一致）；未命中路径与 null 路径跳过；至少命中一条 → true，全部未命中 → 勾选清空、返回 false |
| `setFormValue(String v)` | 单 / 多选 | `getFormValue` 的逆函数（往返恒等）；**替换语义**：先清空再置命中项；空串 / null → 清空；未命中的路径忽略不抛，全部未命中 → 空。单选按 `" / "` 拆标签，多选按 `,` 拆路径、路径内按 `/` 拆标签（逐段 trim、空段丢弃） |

模式不符抛 `IllegalArgumentException`：多选模式调 `setSelectedPath`、单选模式调 `setSelectedPaths`；参数为 null 同样抛 IAE。
回填后触发框文案与 AccessibleName 同步刷新；弹层开着时列随新选中态重建。

```java
import java.util.Arrays;
import java.util.List;
import org.swelement.ui.AstCascader;

AstCascader.Option gd = new AstCascader.Option("广东");
AstCascader.Option gz = new AstCascader.Option("广州");
gz.addChild(new AstCascader.Option("天河区"));
gz.addChild(new AstCascader.Option("越秀区"));
gd.addChild(gz);

// 单选：整条命中才选中；未命中返回 false 且保持原选中
AstCascader single = new AstCascader(Arrays.asList(gd), 3);
boolean hit = single.setSelectedPath(Arrays.asList("广东", "广州", "天河区"));   // true
boolean miss = single.setSelectedPath(Arrays.asList("广东", "佛山"));           // false，仍为天河区
single.setFormValue("广东 / 广州 / 越秀区");   // 字符串回填（替换语义）
single.setFormValue("");                       // 空串 / null → 清空

// 多选：替换语义（先清空再置命中项），至少命中一条返回 true
AstCascader multi = new AstCascader(Arrays.asList(gd), 3);
multi.setMultiple(true);
List<List<String>> saved = Arrays.asList(
        Arrays.asList("广东", "广州", "天河区"),
        Arrays.asList("广东", "广州", "越秀区"));
boolean any = multi.setSelectedPaths(saved);   // true
String v = multi.getFormValue();               // "广东/广州/天河区,广东/广州/越秀区"
multi.setFormValue(v);                         // 往返恒等：选中态不变
```

- **标签限制（仅 setFormValue）**：标签本身含 `/` 或 `,`、或有首尾空白 / 空标签时，字符串无法无损拆分
  （逐段 trim、空段丢弃）——这类标签改用 `setSelectedPath(s)`：显式 API 按 `equals` 精确匹配（不 trim），不受此限。
- **替换语义对齐 AstSelect，但事件行为不同**：AstSelect 的 `setFormValue` 会差异广播选择监听；Cascader 程序写值
  **不广播** `selectionListener`——`setFormValue` / `setSelectedPath` / `setSelectedPaths` 均静默（与 setDate / clear
  家族口径一致，监听器只由用户交互触发）。回填后需要联动时由调用方显式执行。
- **行为变化（缺陷修复）**：A2 前 `setFormValue` 忽略入参、一律清空——编辑表单经 `setFormValue`（FormValueProvider
  契约）回显已存值无效，`AstForm.reset()` 也把级联字段清空；A2 起前者正常回显，后者（逐字段 resetField →
  setFormValue）把级联字段恢复到 `addField` 时的初值。

## 禁用态（setEnabled · A2 · 2026-11-08）

`setEnabled(false)` 真正生效（A2 前弹层开合无禁用门——缺陷修复），四路语义：

- **触发框点击被拦**：禁用级联到内层触发框（呈既有禁用外观），点击不弹出；
- **程序开合被拦**：`showCascader()` / `toggle()` 禁用时直接返回（`hideCascader()` 不拦，收起总是允许）；
- **禁用即收起**：禁用瞬间弹层开着 → 立即收起；
- **值设置照常**：`setSelectedPath(s)` / `setFormValue` / `clear` 不受禁用约束——表单只读回填场景：

```java
import java.util.Arrays;
import org.swelement.ui.AstCascader;
import org.swelement.ui.AstForm;

AstCascader.Option gd = new AstCascader.Option("广东");
AstCascader.Option gz = new AstCascader.Option("广州");
gz.addChild(new AstCascader.Option("天河区"));
gd.addChild(gz);

AstCascader region = new AstCascader(Arrays.asList(gd), 3);
AstForm form = new AstForm();
form.addField("地区", region);
form.setFieldEnabled("地区", false);           // 只读展示：点击 / showCascader / toggle 均不弹出
region.setFormValue("广东 / 广州 / 天河区");     // 回填照常（禁用不约束值设置）
boolean open = region.isOpen();                 // false
```
