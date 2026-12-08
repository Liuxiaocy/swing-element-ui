# ChatList 聊天气泡列表

LLM 对话的双角色气泡列表（AI 组件族 3/4）：USER 右侧主色淡底纯文本气泡、ASSISTANT 左侧 fillBase 描边气泡（markdown 终渲），组合 Typewriter（B1）实现流式打字上屏、流结束自动换装 Markdown（B2）终渲，明暗主题全量映射 token。

## 基本用法

`addMessage(Role, String)` 追加完成态消息（任意线程可调，内部自动落 EDT）：USER 走纯文本气泡，ASSISTANT 走 markdown 终渲气泡。

```java
import org.swelement.ui.AstChatList;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstChatList chat = new AstChatList();
content.add(chat);

chat.addMessage(AstChatList.Role.USER, "用三句话介绍一下流式渲染");
chat.addMessage(AstChatList.Role.ASSISTANT, "**流式渲染**指分片到达逐段上屏。\n\n- 降低首字等待\n- 视觉反馈连续");
```

## 流式回复

`beginStreaming()` 追加一个空的 ASSISTANT 流式气泡（内容件为 Typewriter）；`appendStreaming(String)` 透传打字机追加（任意线程可调）；`endStreaming()` 把末气泡内容件**换装**为 Markdown 终渲（原文 = 流式累计文本）并重排。连续两次 `beginStreaming` 会追加两个流式气泡，分片投递末位（活跃）气泡，`endStreaming` 只换装末气泡。

```java
import org.swelement.ui.AstChatList;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstChatList chat = new AstChatList();
content.add(chat);

chat.addMessage(AstChatList.Role.USER, "流式问题");
chat.beginStreaming();                  // 空的 ASSISTANT 流式气泡（打字光标闪烁）
chat.appendStreaming("流式分片一，");    // 任意线程可调（LLM 网络回调线程直调即可）
chat.appendStreaming("流式分片二。");
chat.endStreaming();                    // Typewriter -> Markdown 终渲 + 重排
```

## 放入滚动容器

组件实现 `Scrollable`：宽度随视口（不出现横向滚动条），高度按内容增长。放在 `JScrollPane` 中时自带**贴底滚动**——仅当用户原本停在底部附近（视口底距 < 40px）时新内容才跟随滚动，上翻阅读不打扰。可选安装主题化滚动条（AstScrollBarUI）。

```java
import org.swelement.ui.AstChatList;
import org.swelement.framework.AstScrollBarUI;
import javax.swing.JScrollPane;

AstChatList chat = new AstChatList();
JScrollPane scrollPane = new JScrollPane(chat);
AstScrollBarUI.install(scrollPane);   // 可选：主题化滚动条
```

## ChatList 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| addMessage | 追加完成态消息（USER=纯文本气泡 / ASSISTANT=markdown 终渲；text 为 null 视为空串；任意线程可调） | Role, String | — |
| beginStreaming | 开始一轮流式：追加空 ASSISTANT 流式气泡（Typewriter）；连续调用追加多个，末位为活跃（任意线程可调） | — | — |
| appendStreaming | 追加流式分片（透传末位 Typewriter.append；无活跃气泡 / null / 空串为 no-op；任意线程可调） | String | — |
| endStreaming | 结束流式：末气泡 Typewriter 换装 Markdown 终渲并重排（无流式气泡时 no-op 不炸；任意线程可调） | — | — |
| isStreaming | 当前是否有活跃流式气泡 | — | boolean |
| getMessageCount | 消息条数（含进行中的流式气泡） | — | int |

## 设计说明

- 布局：`setLayout(null)` 自管 doLayout（同 Timeline 样板）——y 累进 + `Space.MD` 行距；USER 右对齐 / ASSISTANT 左对齐；气泡宽 = min(容器宽×0.75, 560)（0.75 与 560 为布局常量，560 系内容件 Typewriter/Markdown 同款上限口径）；气泡高 = 内容高 + 上下内边距（`Space.SM`）。
- 高度口径：ASSISTANT 的 markdown 高度按「先 setBounds 定宽 → doLayout 透传 → 取 preferred 高」取得（Markdown 未定宽时的首选高按不折行口径，定宽后才精确）；流式/USER 纯文本按打字机同公式直算（CJK 逐字折行 + `\n` 强制分行）。
- USER 气泡底色（对比度裁定）：取 `primaryFillTint`（primary 淡底）——light `#ECF5FF` 对 textPrimary 实测 11.83:1；dark 半透明 α18 叠 fillBlank 不透明化后实测 13.93:1，双主题均超 WCAG AA 4.5:1（备选 fillLight 亦达标，但 primary 淡底保「user=主色系」语义）。ASSISTANT 气泡 `fillBase` 底 + `borderBase` 1px 描边。
- 流式换装：`endStreaming` 先 `complete()` 内嵌打字机（停光标通道、触发其完成回调）再换装；换装后组件树中不再残留 Typewriter。
- 生命周期：`removeNotify` 失效布局缓存；`dispose` 对仍在流式的内嵌打字机逐个 `complete()`（共享时钟收口，B1 侧终态门保证不复活）。

## 滚动 / 删除 / 思考 / 链接回调（W15-T2）

- `scrollToBottom()` 显式贴底（无视 sticky/autoScroll；空列表 no-op）；
- `setAutoScroll(boolean)` 贴底跟随开关（**默认 true 零变化**；距底 40px 阈值带内新增跟随
  ——阈值常量化语义钉死，显式 scrollToBottom 不受限）；
- `removeMessage(int)` / `removeLastMessage()` 删除（计数/组件树/首选高同步；越界 IAE；
  removeLastMessage 空表 no-op；被删流式气泡先 complete 收口内嵌 Typewriter）；
- `setThinking(boolean)` 独立思考指示行（**不占 getMessageCount()**——状态非消息口径）；
- `addLinkListener(Consumer<String>)` 助手气泡内 Markdown 链接点击经 relay 转发（收链接
  文本）。监听器由组件强引用持有，匿名 lambda 可以直接传入。短命对象监听长命组件时，在销毁时调用 `remove`。

```java
import org.swelement.ui.AstChatList;
import java.util.function.Consumer;

AstChatList chat = new AstChatList();
chat.addMessage(AstChatList.Role.USER, "你好");
chat.addMessage(AstChatList.Role.ASSISTANT, "见 [手册](https://example.com/manual)");

chat.setAutoScroll(true);          // 默认 true；false 时贴底带内（距底 40px）新增不跟随
chat.scrollToBottom();             // 显式贴底
int n = chat.getMessageCount();    // -> 2（思考行不占计数）
chat.removeLastMessage();          // 删末条（空表 no-op）
chat.setThinking(true);            // 独立思考行
final Consumer<String> onChatLink = new Consumer<String>() {
    public void accept(String linkText) { /* -> "手册"（链接文本） */ }
};
chat.addLinkListener(onChatLink);
