# Mentions 提及输入

`@` 触发弹人选列表、键盘/鼠标选择、插入提及。

```java
import org.swelement.ui.AstMentions;
import java.util.Arrays;
import java.util.List;

AstMentions mentions = new AstMentions();
mentions.setItems("张三", "李四", "王五");
mentions.addMentionListener(new java.util.function.Consumer<List<String>>() {
    public void accept(List<String> names) { System.out.println("提及: " + names); }
});
new javax.swing.JPanel().add(mentions);
```

## 交互

- 键入 `@` 后紧跟文字 → 实时过滤候选（contains，大小写不敏感）
- ↑/↓ 移动 / Enter 选中 / Esc 关闭 / 鼠标点击同径
- 选中后替换 `@xx` 为 `@全名 `（含尾空格）

## 方法

| 方法 | 说明 |
|---|---|
| `AstMentions()` | 构造 |
| `setItems(String...)` | 候选列表（null 元素 IAE） |
| `addMentionListener(Consumer<List<String>>)` | 提及变更回调 |
| `getMentioned()` | 当前已提及名单 |
| `getText()` / `setText(String)` | 全文读写 |

自检：`java -ea -cp out org.swelement.ui.AstMentions`
