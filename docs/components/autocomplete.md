# Autocomplete 自动完成

包装既有输入框，按当前文本包含匹配候选并在输入框下方弹出候选列表。

## 基本用法

```java
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstInput;

// 组合而非继承：构造时传入任意既有 AstInput（null 抛 IllegalArgumentException）
AstInput input = new AstInput("请输入框架名");
AstAutoComplete ac = new AstAutoComplete(input);

// 候选列表（自动去重，null 单项忽略）
ac.setSuggestions("swing", "swt", "javafx", "spring");

// 确认选择回调（Enter 或点击候选触发）
ac.addCompletionListener(v -> System.out.println("选中: " + v));
```

## 匹配与交互

- 包含匹配：候选包含当前输入文本即命中（先 trim、忽略大小写），最多展示 8 条，按候选原顺序截断；
- 键盘 ↑/↓ 移动高亮、Enter 确认回写文本、Esc 关闭；鼠标点击候选同径回写；
- 命中片段加粗 + 主题色高亮（对弹层底对比度 ≥ 4.5:1，WCAG AA）；
- 空文本 / 无匹配不弹浮层；失焦自动收起。

## 尺寸档位

```java
import org.swelement.ui.AstAutoComplete;
import org.swelement.ui.AstInput;

AstInput input = new AstInput("档位");
AstAutoComplete ac = new AstAutoComplete(input);
ac.setSize(AstAutoComplete.SIZE_LARGE);    // 高 40
ac.setSize(AstAutoComplete.SIZE_DEFAULT);  // 高 32（默认档）
ac.setSize(AstAutoComplete.SIZE_SMALL);    // 高 28
```

## Autocomplete 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| input | 被包装的输入框（构造必填，null 抛 IAE） | AstInput | — | — |
| suggestions | 候选列表（去重；null/空清空并收起浮层） | List / String... | — | 空 |
| size | 尺寸档位（透传内嵌输入框） | int | SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL | SIZE_DEFAULT |

## 方法

| 方法 | 说明 |
|---|---|
| `setSuggestions(List<String>)` / `setSuggestions(String...)` | 设置候选列表（null 单项忽略） |
| `addCompletionListener(Consumer<String>)` | 确认选择回调（null 抛 IAE） |
| `removeCompletionListener(Consumer<String>)` | 移除回调 |
| `getInput()` | 取被包装的输入框 |
| `setSize(int)` / `setSize(SizeTier)` | 尺寸档位（非法档抛 IAE，SizeTier 为类型安全入口） |
| `getSizeTier()` | 查询当前尺寸档位 |

自检：`java -ea -cp out org.swelement.ui.AstAutoComplete`
