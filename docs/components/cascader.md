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
cascader.setSelectionListener(
        new java.util.function.Consumer<java.util.List<String>>() { public void accept(java.util.List<String> path) { /* 处理选中路径 */ } });
```

## 单选与路径读取

逐级点击到叶子（或到达最大层级）完成选择：触发框显示用 `" / "` 连接的路径，弹层自动关闭；中间层节点可逐级导航，`levels` 之后的层级按叶子处理不再展开。

```java
AstCascader cascader = new AstCascader(
        java.util.Arrays.asList(new AstCascader.Option("全部")), 1);
cascader.setSelectionListener(
        new java.util.function.Consumer<java.util.List<String>>() { public void accept(java.util.List<String> path) { /* ... */ } });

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

弹层列宽 160px、行高 32px、单列超过 8 行出滚动条；展开新列时弹层自动撑宽并重新定位，点击弹层外部自动关闭。组件实现 `FormValueProvider` / `FormInvalidMarker`，可直接加入 `AstForm.addField` 参与校验与取值（多选取值为路径用 `/` 连接、路径间用 `,` 分隔）。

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
| AstCascader | 构造级联选择器（null / 空列表 / 含 null 项 / levels &lt; 1 抛 IAE） | List&lt;Option&gt; options, int levels | 构造器 |
| setSelectionListener | 选择回调（单选叶完成 / 多选勾选 ON 时触发，参数为完整路径） | Consumer&lt;List&lt;String&gt;&gt; l | void |
| getSelectedPath | 当前选中路径标签（多选返回首条勾选路径；未选为空表） | — | List&lt;String&gt; |
| getSelectedPaths | 全部选中路径（多选每条勾选叶一条完整路径，树先序） | — | List&lt;List&lt;String&gt;&gt; |
| setMultiple / isMultiple | 切换多选（清空当前选中）/ 查询多选 | boolean multiple / — | void / boolean |
| clear | 清空选中 / 勾选，触发框回占位符 | — | void |
| showCascader / hideCascader / toggle | 展开 / 收起 / 开关弹层 | — | void |
| isOpen | 弹层是否打开 | — | boolean |
| setPlaceholder | 设置占位符（null 抛 IAE） | String s | void |
| getFormValue | 表单取值（单选 `" / "` 连接；多选 `,` 分隔） | — | String |
| setFormValue | 表单值写回（暂不支持回填，忽略入参仅清空选中） | String v | void |
| setInvalid | 校验失败红框开关 | boolean inv | void |
| setSize | 尺寸档位（int 或 SizeTier 枚举，越界抛 IAE） | int t 或 SizeTier tier | void |

选项模型 `AstCascader.Option`：`Option(String label)`（公开终态字段 `label`）、`addChild(Option)`、`getChildren()`、`hasChildren()`。

## 弹层键盘（W3-3b · 2026-10-26）

↑/↓ 移动当前列激活行（clamp 不环绕）；→ 展开有子项（进列、游标归零）或直接选定叶子；
← 回上一级（游标回位该级路径项）；Enter = 激活项点击（有子展开、叶子选定——单值收起、
多选勾选，走既有路径回调）。Esc 关闭（AnimatedPopup 全局栈）。键位随弹层装卸
（关闭即摘、游标清空）；激活行画 focusRing 内缩环（focus-visible 同视觉语言）。
