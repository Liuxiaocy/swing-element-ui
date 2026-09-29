# Cascader 级联选择器

N 级层级选择（省→市→区、车间→产线→工位）：`AstCascader` 继承
`AstContainerComponent`，实现 `FormValueProvider`（表单取值）与
`FormInvalidMarker`（错误红框）。点击触发框（AstSelect 同款输入框外观）弹出
AnimatedPopup，内部多列横向并排（每列宽 160px、超过 8 行滚动），点击选中项驱动
下一列。选项为 `Option` 树，构造时一次性给定。

## 快速开始

```java
import java.util.ArrayList;
import java.util.List;
import org.swelement.ui.AstCascader;

AstCascader.Option gd = new AstCascader.Option("广东");
AstCascader.Option gz = new AstCascader.Option("广州");
gz.addChild(new AstCascader.Option("天河区"));
gz.addChild(new AstCascader.Option("越秀区"));
gd.addChild(gz);
AstCascader.Option sz = new AstCascader.Option("深圳");
sz.addChild(new AstCascader.Option("南山区"));
gd.addChild(sz);

List<AstCascader.Option> options = new ArrayList<AstCascader.Option>();
options.add(gd);

AstCascader cascader = new AstCascader(options, 3);   // levels = 最大级联层级（>=1）
cascader.setPlaceholder("请选择城市");
cascader.setSelectionListener(path -> System.out.println("选中: " + path));
```

## 选择与监听

- **单选**：逐级点击到叶子（或到达最大层级）完成选择——触发框显示路径（`" / "`
  连接）、回调 `setSelectionListener(Consumer<List<String>>)`（选中路径的标签列表）、
  弹层自动关闭；
- `getSelectedPath()`——当前选中路径标签（未选为空表）；
- `clear()`——清空选中，触发框回到占位符；
- 中间层节点可逐级导航；`levels` 之后的层级不再展开（该节点按叶子处理）。

```java
import org.swelement.ui.AstCascader;
import java.util.Arrays;

AstCascader cascader = new AstCascader(
        Arrays.asList(new AstCascader.Option("全部")), 1);
cascader.setSelectionListener(path -> { });

// 逐级点击「广东 / 广州 / 天河区」后：
java.util.List<String> path = cascader.getSelectedPath();   // ["广东", "广州", "天河区"]
String value = cascader.getFormValue();                     // "广东 / 广州 / 天河区"
cascader.clear();                                           // 回到占位符
```

## 多选（叶级勾选）

`setMultiple(true)` 开启（B2）：叶子行首出现勾选框，**父节点点击仅导航展开、不产生
勾选**；勾选/取消勾选叶节点后弹层保持打开，可连续勾选多项。

- `getSelectedPaths()`——每条勾选叶节点一条**完整路径**（树先序），如
  `[["广东","广州","天河区"], ["广东","广州","越秀区"]]`；
- 勾选 ON 时触发 `setSelectionListener` 回调（完整路径；**取消勾选不触发**）；
- 触发框显示 pill 标签：放不下的折叠为 `+N`，首个超宽省略号截断；
- 切换模式（`setMultiple(false)`）与 `clear()` 均清空全部勾选；
- 单选 API 在多选下的口径：`getSelectedPath()` 返回**首条**勾选路径（无勾选为空表）。

```java
import org.swelement.ui.AstCascader;
import java.util.Arrays;
import java.util.List;

AstCascader cascader = new AstCascader(
        Arrays.asList(new AstCascader.Option("全部")), 1);
cascader.setMultiple(true);                  // 叶级勾选；切换模式清空当前选中
cascader.setSelectionListener(path -> { });

// 勾选若干叶子后：
List<List<String>> paths = cascader.getSelectedPaths();   // 每条勾选叶一条完整路径
boolean multi = cascader.isMultiple();
```

## 弹层控制

```java
import org.swelement.ui.AstCascader;
import java.util.Arrays;

AstCascader cascader = new AstCascader(
        Arrays.asList(new AstCascader.Option("全部")), 1);

cascader.showCascader();     // 程序化展开（点击触发框同路径）
boolean open = cascader.isOpen();
cascader.toggle();           // 开↔关
cascader.hideCascader();     // 收起
```

- 弹层列宽 160px、行高 32px、单列超过 8 行出纵向滚动条；
- 展开新列时弹层自动撑宽并重新定位（AnimatedPopup relayout，新列完整可见）；
- 点击弹层外部按 AnimatedPopup 全局规则关闭。

## 表单集成与尺寸

- `getFormValue()`——单选：路径用 `" / "` 连接（如 `"广东 / 广州 / 天河区"`）；
  多选：每条路径用 `/` 连接、路径间用 `,` 连接（如
  `"广东/广州/天河区,广东/广州/越秀区"`）；
- `setFormValue(String)`——回填暂不支持，忽略入参、仅清空当前选中（表单 reset
  语义）；`addField("城市", cascader, ...)` 即可参与 [Form](form.md) 校验与取值；
- `setInvalid(boolean)`——true 时触发框换 1px danger 红框（AstForm 校验失败自动
  调用，组件实现 `FormInvalidMarker`）；
- `setSize(tier)`——三档触发框高 40/32/28（`SIZE_LARGE`/`SIZE_DEFAULT`/`SIZE_SMALL`，
  或类型安全的 `setSize(SizeTier)`；越界 IAE）。

## 方法总表

AstCascader 公开成员全列（1 构造器 + 18 方法），另有选项模型 `Option` 与档位常量。

### 构造与选择

| 方法 | 说明 |
|---|---|
| `AstCascader(List<Option>, int levels)` | 构造（根选项列表 + 最大层级；null/空列表/含 null 项/levels < 1 抛 IAE） |
| `setSelectionListener(Consumer<List<String>>)` | 选择回调（单选叶完成 / 多选勾选 ON 时触发，参数为完整路径标签；null 抛 IAE） |
| `getSelectedPath()` | 当前路径标签（单选；多选返回首条勾选路径） |
| `getSelectedPaths()` | 全部选中路径（多选每条勾选叶一条完整路径；单选一条；未选空表；防御性新集合） |
| `clear()` | 清空选中/勾选，触发框回占位符 |

### 多选

| 方法 | 说明 |
|---|---|
| `setMultiple(boolean)` | 切换多选（清空当前选中/勾选；弹层开着立即重建列） |
| `isMultiple()` | 是否多选（默认 false） |

### 弹层

| 方法 | 说明 |
|---|---|
| `showCascader()` / `hideCascader()` | 展开 / 收起弹层 |
| `toggle()` | 开↔关切换 |
| `isOpen()` | 弹层是否打开 |

### 显示与集成

| 方法 | 说明 |
|---|---|
| `setPlaceholder(String)` | 占位符（null 抛 IAE） |
| `getFormValue()` | 表单取值（单选 `" / "` 连接 / 多选 `,` 分隔、路径内 `/` 连接） |
| `setFormValue(String)` | 回填暂不支持——忽略入参、仅清空选中 |
| `setInvalid(boolean)` | 错误红框开关（FormInvalidMarker） |
| `setSize(int)` / `setSize(SizeTier)` | 尺寸档位（40/32/28；int 越界抛 IAE） |
| `getPreferredSize()` / `getMinimumSize()` | 触发框尺寸（随档位） |

选项模型 `AstCascader.Option`：`Option(String label)`（label null 抛 IAE，公开终态
字段 `label`）、`addChild(Option)`（null 抛 IAE）、`getChildren()`、`hasChildren()`。
常量：`SIZE_LARGE = 0 / SIZE_DEFAULT = 1 / SIZE_SMALL = 2`。

## 相关组件

- [Select](select.md)——单层下拉（含多选标签同款视觉）；
- [Tree](tree.md)——树形导航控件（展开/折叠 + 复选）；
- [Form](form.md)——Cascader 可直接 addField（实现 FormValueProvider）。

## V1 边界

- 选项一次性给定，**无懒加载**（下级数据须构造前挂好）；
- 无搜索/过滤、无「勾选父 = 全选子」语义（多选仅叶级勾选）；
- 多选勾选回调只在勾选 ON 时触发（取消不触发）；需要全量口径用
  `getSelectedPaths()` 轮询或表单取值；
- `setFormValue` 不回填选中（表单 reset 后 Cascader 回到占位符）；
- levels 构造时固定，无「任意深度自动展开」。

自检：`java -ea -cp out org.swelement.ui.AstCascader`
