# Typewriter 流式打字机

LLM 流式回复上屏的文本组件（AI 组件族 1/4）：分片追加、CJK 自动折行、流式态末行打字光标（方波闪烁）、完成回调。

## 基本用法

`append(String)` 追加分片（任意线程可调，内部自动落 EDT），流结束后调 `complete()` 收尾——停光标并触发完成回调。

```java
import org.swelement.ui.AstTypewriter;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstTypewriter tw = new AstTypewriter();
content.add(tw);

tw.append("你好，");
tw.append("我是流式回复的助手。");
tw.complete();   // 流结束：停光标 + 触发完成回调
```

## 流式回调

`addCompletionListener(Runnable)` 注册完成回调（监听器由组件强引用持有，匿名 lambda 可直接传入；`complete()` 状态迁移时触发一次，幂等 `complete` 不重复触发）。

```java
import org.swelement.ui.AstTypewriter;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstTypewriter tw = new AstTypewriter();
content.add(tw);
tw.addCompletionListener(new Runnable() {
    public void run() {
        System.out.println("流式完成: " + tw.getText());
    }
});
tw.append("回答分片 1");
tw.append("回答分片 2");
tw.complete();
```

## 关闭打字光标

流式态默认在末行尾部绘制 2px 闪烁竖线；`setTypingCaretEnabled(false)` 可关闭（如截图/无闪烁场景）。全局动画禁用（`Animator.setAnimationsEnabled(false)`）时光标自动常显。

```java
import org.swelement.ui.AstTypewriter;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstTypewriter tw = new AstTypewriter();
tw.setTypingCaretEnabled(false);   // 不画打字光标
content.add(tw);
tw.append("无光标的流式文本");
tw.complete();
```

## Typewriter 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| append | 追加一个流式分片（null/空串为 no-op；首次有效追加进入流式态；任意线程可调） | String | — |
| complete | 结束流式态（幂等；状态迁移时停光标并触发完成回调一次；任意线程可调） | — | — |
| isStreaming | 当前是否流式态 | — | boolean |
| setText | 整体替换文本并复位为非流式（null 视为空串；不触发完成回调） | String | — |
| getText | 获取当前全量文本（线程安全） | — | String |
| addCompletionListener | 注册完成回调（监听器由组件强引用持有，匿名 lambda 可直接传入；null 忽略） | Runnable | — |
| removeCompletionListener | 摘除完成回调（幂等） | Runnable | — |
| setTypingCaretEnabled | 打字光标开关（默认开） | boolean | — |
| isTypingCaretEnabled | 查询打字光标开关 | — | boolean |

## 设计说明

- 折行：CJK 逐字折行（同 Timeline 描述折行），支持 `\n` 强制分行，无行数上限——流式回复不截断信息。
- 颜色/间距全走主题 token：正文与光标 `textPrimary`、底 `fillBlank`、内边距 `spaceSm`，明暗主题自适应。
- 首选宽 440（同 Timeline 惯例）；放入容器后按实际宽度折行。
- `removeNotify()` 自动停闪烁通道，出显示层级零 CPU。

## stop / finishNow（W15-T2）

`stop()` 中途停——**已打文字保留**、完成回调不触发（文本/流式态原样）；`finishNow()`
中途调用立即全文上屏 + 完成回调**恰一次**（无打印 no-op）；`complete()` 既有语义不变
（只切流式态收尾，**不停**逐字表——坑①行为核验钉在案）。

```java
import org.swelement.ui.AstTypewriter;

AstTypewriter tw = new AstTypewriter();
tw.typeAll("一段较长的回复文本，逐字上屏。", 40);
tw.stop();        // 中途停：已打文字保留、不触发完成回调
tw.finishNow();   // 立即全文上屏并恰一次完成回调（无打印时 no-op）
String text = tw.getText();   // -> 全文
