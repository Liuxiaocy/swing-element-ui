# SearchInput 搜索框

搜索图标 + 输入框 + 可选搜索按钮的专用组合；回车与按钮触发同一回调。

## 基本用法

```java
import org.swelement.ui.AstSearchInput;
import java.util.function.Consumer;

AstSearchInput search = new AstSearchInput("搜索关键词");
search.setColumns(24);

// 回车或点击右侧 PRIMARY 按钮触发（EDT 上执行）
Consumer<String> onSearch = keyword -> System.out.println("搜索: " + keyword);   // 强引用持有（弱引用多播）
search.addSearchListener(onSearch);   // A5 弱引用多播；旧单槽 setSearchListener 已弃用
```

## 无按钮模式

```java
import org.swelement.ui.AstSearchInput;

AstSearchInput search = new AstSearchInput("搜索关键词");
search.setShowButton(false);   // 隐藏右侧按钮，仅回车触发；首选宽度相应收窄
```

## 实时搜索

```java
import org.swelement.ui.AstSearchInput;

AstSearchInput search = new AstSearchInput("搜索关键词");
search.setLiveSearchEnabled(true);   // 键入停顿去抖后触发回调（默认关；回车/按钮仍即时触发）
```

## 禁用级联（W12-T1）

`setEnabled(false)` 覆写级联**双口**：内嵌输入框与右侧搜索按钮同步禁用——内层不再可键入、
按钮不可点（此前只置外层 enabled 位，内层仍可编辑）；`setEnabled(true)` 双口一并恢复。
表单只读场景 `AstForm.setFieldEnabled` 对本组件真正生效。

```java
import org.swelement.ui.AstSearchInput;

AstSearchInput search = new AstSearchInput("搜索关键词");
search.setEnabled(false);   // 输入框 + 搜索按钮同步禁用
search.setEnabled(true);    // 双口一并恢复
```

## SearchInput 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| placeholder | 占位提示文字（null 按空串处理） | String | — | "" |
| columns | 内嵌输入框列数（决定首选宽度） | int | — | — |
| showButton | 是否显示右侧搜索按钮 | boolean | — | true |
| liveSearch | 实时去抖搜索开关（去抖档取主题 delayDebounce，默认 200ms） | boolean | — | false |

## 方法

| 方法 | 说明 |
|---|---|
| `addSearchListener(Consumer<String>)` / `removeSearchListener(Consumer<String>)` | 注册 / 注销搜索监听（A5 弱引用多播，注册序触发；回车/按钮/实时搜索路径回调，收当前输入文本；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） |
| `setSearchListener(Consumer<String>)` | **已弃用**（A5 单槽遗留口，二次注册覆盖；本口 null 仅清除回调，语义保留）——改用 addSearchListener / removeSearchListener |
| `getText()` / `setText(String)` | 输入文本读写（代理内嵌输入框） |
| `isShowButton()` / `setShowButton(boolean)` | 按钮显隐 |
| `setLiveSearchEnabled(boolean)` / `isLiveSearchEnabled()` | 实时搜索开关 |
| `setColumns(int)` | 内嵌输入框列数 |
| `setEnabled(boolean)` | 启用 / 禁用（W12-T1 覆写级联双口）：同步内嵌输入框与搜索按钮——内层不再可键入、按钮不可点（AstForm.setFieldEnabled 真正生效） |
| `requestFocusInWindow()` / `requestFocus()` / `requestFocus(boolean)` / `isFocusOwner()` / `hasFocus()` | 焦点五件套转发内层文本组件（A1）：委托内嵌 AstInput，两级级联直达内层文本框；`requestFocus()` 为 void，其余返回 boolean；外层非 Tab 停靠点；点击输入区装饰即进入输入 |

回调契约：收当前输入文本，不 trim、不清空——搜索语义保留关键词以便修改。

焦点委托（A1）：外层组合容器不是 Tab 停靠点，`search.requestFocusInWindow()` 经内嵌 AstInput
级联到内层文本框——页面装配后编程聚焦搜索框直调组件即可；点击输入区的边框 / 搜索图标等装饰区
由内嵌 AstInput 直接转入输入，右侧按钮点击仍是搜索语义。

自检：`java -ea -cp out org.swelement.ui.AstSearchInput`
