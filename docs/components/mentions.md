# Mentions 提及输入

`@` 触发弹人选列表、键盘/鼠标选择、插入提及。

```java
import org.swelement.ui.AstMentions;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

AstMentions mentions = new AstMentions();
mentions.setItems("张三", "李四", "王五");
Consumer<List<String>> onMention = names -> System.out.println("提及: " + names);   // 强引用持有（弱引用多播）
mentions.addMentionListener(onMention);
new javax.swing.JPanel().add(mentions);
```

## 交互

- 键入 `@` 后紧跟文字 → 弹出候选并**实时过滤**（每敲一个字符立即生效）：匹配口径为
  「候选名**包含** @ 之后的查询词」，大小写不敏感——如候选 `张三` 键入 `@张` 命中、
  键入 `@zs` / `@zhangsan` **命中**（2026-11-28 起支持拼音匹配，见下「拼音匹配」）
- 查询词无任何命中 → 弹层自动收起；退格回到有命中的查询词 → 弹层重新弹出
- ↑/↓ 移动 / Enter 选中 / Esc 关闭 / 鼠标点击同径
- 选中后替换 `@xx` 为 `@全名 `（含尾空格）
- 候选弹层**贴近光标所在行**（2026-11-28 起）：锚点 = 光标行下缘 + 光标 x，随输入跟随；
  屏幕下方放不下整层时翻到光标行上方（此前锚在组件底部，高输入区时光标与弹层相距过远）

### 拼音匹配（2026-11-28 起）

查询词为**纯 ASCII 字母**时，除文字包含外还按拼音双口径匹配（大小写不敏感）：

- 全拼（前缀/包含）：`@zhangsan` / `@zhang` / `@angsan` 命中 `张三`
- 首字母缩写：`@zs` 命中 `张三`、`@ls` 命中 `李四`

数据为内置资源（Unicode Unihan `kMandarin` 生成，CJK 基本区 20791 字、去声调、多音字取
首音；再生成工具 `tools/PinyinGen.java`）。资源被裁剪的环境自动降级为纯文字匹配。汉字查询
仍走文字包含（原口径不变）。

## 提及监听（A5 行为修复）

`addMentionListener` 为**真追加**的弱引用多播（按注册序触发，每监听器收独立名单拷贝），配对
`removeMentionListener` 注销（null/未注册无操作）。**弱引用持有**——监听器须保持强引用（实际工程存为
页面/控制器字段），匿名 lambda 直接传入且无外部引用会被 GC 后静默失效。

A5 前该方法名为 add 实为单槽直赋，三处行为随规范修正：① 二次调用由**覆盖**先前监听器改为**追加**
（两个监听器都收到）；② `addMentionListener(null)` 由「清除监听」改为抛 IllegalArgumentException
——注销改走 `removeMentionListener`；③ 引用强度由单槽**强持**改为**弱引用**——A5 前匿名 lambda
直传长期有效，A5 后无外部强引用者会在 GC 后静默失效，须改持有（其余组件旧 setter 的 legacy 槽
仍为强引用，不受影响）。

## Enter 提交（W11）

`setSubmitListener(Consumer<String>)`：内层文本区 **Enter（候选弹层关闭时）或 Ctrl+Enter
（恒提交，弹层开亦然）** 按下即回调当前全文；**Shift+Enter 插入换行不提交**（Element 惯例）；
**@ 候选弹层开时 Enter 仍为选中候选**（替换 `@xx` 为全名，既有语义优先，不提交）。
独占槽语义：重复 `set` 替换先前提交监听器（含经 `addSubmitListener` 追加的），
`setSubmitListener(null)` 清除全部（AstScanField.setScanListener(null) 同款）；多播需求用
`addSubmitListener` / `removeSubmitListener`。A5 持有纪律：弱引用多播——匿名 lambda 无外部
引用会被 GC 后静默失效，请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.ui.AstMentions;
import java.util.function.Consumer;

AstMentions m = new AstMentions();
m.setItems("张三", "李四");
// 强持有（A5 弱引用纪律——匿名 lambda 无外部引用会被 GC 静默失效）
final Consumer<String> onSubmit = text -> System.out.println("已提交：" + text);
m.setSubmitListener(onSubmit);   // 独占槽：重复 set 替换、null 清除
m.setText("工单已下发");
// 聚焦内层文本区后：Enter → 已提交：工单已下发；Ctrl+Enter 同（弹层开亦然）；
// Shift+Enter → 插入换行不提交；键入 @张 后弹层开时 Enter → 选中候选（不提交）
m.setSubmitListener(null);       // 清除（此后 Enter 不再派发提交）
```

## 对象提及（W12-T2）

`setItems(List<T>, Function<T, String>)` 注册**对象名单**：`@` 交互仍按名字（Function 提炼），
`getMentionedItems()` 按**名单序**回已提及的**对象本体**——业务侧拿到真实载荷新通道。

- `getMentioned()`（既有）回**名字**列表；`getMentionedItems()` 回**对象**列表——对象通道下
  两口径同序逐位对应（javadoc 写死），按需取用；**字符串模式（`setItems(String...)`）无对象
  映射——回空列表**（探针实证；仅经对象通道载入的名字有映射，程序文本直写同跳过）；
- 重复名字保留首个对象映射（同 key 后到覆盖无意义）；
- 与远程检索通道（下节）**可并用**：对象通道注册的「名字→对象」映射在检索回填前后保持不变，
  候选池即使是名册的子集，`getMentionedItems()` 仍按名册回对象本体；
- `setEnabled(boolean)` 覆写级联内嵌文本区（W12-T2）：`AstForm.setFieldEnabled` 对本组件真正生效。

```java
import org.swelement.ui.AstMentions;
import org.swelement.ui.AstTransfer;
import java.util.Arrays;

AstMentions m = new AstMentions();
java.util.List<org.swelement.ui.AstTransfer.Item> staff = Arrays.asList(
        new org.swelement.ui.AstTransfer.Item("E-1001", "陈志强"),
        new org.swelement.ui.AstTransfer.Item("E-1002", "林晓芸"));
m.setItems(staff, it -> it.label);          // 名单提炼：@ 候选仍按名字
// 文本中 @ 提及两人后：
java.util.List<String> names = m.getMentioned();           // ["陈志强", "林晓芸"]
java.util.List<Object> objs = m.getMentionedItems();       // [Item(E-1001), Item(E-1002)]——同序回对象
m.setEnabled(false);                        // 级联内嵌文本区
```

## 远程检索通道（W12-T2）

`setSearchListener(BiConsumer<String, Consumer<List<String>>>)`（独占槽语义）：文本变化
（键入与程序 `setText` 皆触发，EDT 上回调）即以 **(当前全文, 候选回填 sink)** 调用——通讯录
人数很多时的远程检索通道。业务侧拿全文自行提取/发起检索，完成后（**任意线程、任意时机**）
调 `sink.accept(候选池)` 回填。

**怎么用（一句话）：监听只负责回「候选池」，`@` 之后的过滤由组件自己完成。**

- 回填后组件按光标处 `@` 之后的查询词，对候选池做与本地名单相同的「包含」过滤并开/收弹层——
  所以监听里**不要**再拿含 `@` 的全文去筛名单：`"@陈"` 不是任何名字的子串，筛出来是空表，
  回填空表等于清空候选，此后 `@` 再无任何反应；
- 回填只替换候选池；null 项宽容忽略；对象通道（`setItems(List, Function)`）注册的名册不变，
  候选池可以是名册的任意子集（远端某一轮只回部分人），对象提及依旧有效，**此前已提及的名字
  也不会因当前池变小而消失**（可提及名单在回填间只增不减；显式 `setItems` 时才重建）；
- sink 回填**不回环**再派本监听（一次输入恰一次回调）；
- 独占槽：重复 set 替换先前监听器；`setSearchListener(null)` 清除。

```java
import org.swelement.ui.AstMentions;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

AstMentions m = new AstMentions();
m.setSearchListener(new BiConsumer<String, Consumer<List<String>>>() {
    @Override public void accept(String text, Consumer<List<String>> sink) {
        // 取正在键入的 @ 查询词（末尾最近的 @ 之后、无空白的片段）；未处于 @ 触发中 = 空串
        int i = text.length() - 1;
        while (i >= 0 && !Character.isWhitespace(text.charAt(i)) && text.charAt(i) != '@') i--;
        String q = i >= 0 && text.charAt(i) == '@' ? text.substring(i + 1) : "";
        // 演示：按查询词从本地通讯录回「候选池」（真实场景替换为远程查询，结果经 sink 回填即可）。
        // 空查询回全量；@ 之后的过滤由组件完成。
        List<String> pool = new ArrayList<String>();
        for (String name : new String[]{"陈志强", "林晓芸", "赵国栋"}) {
            if (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT))) pool.add(name);
        }
        sink.accept(pool);
    }
});
// 聚焦内层文本区后：键入 @ → 弹出全部候选；键入 @陈 → 过滤到「陈志强」；Enter 选中 → 文本变为 "@陈志强 "
m.setSearchListener(null);   // 清除
```

## 方法

| 方法 | 说明 |
|---|---|
| `AstMentions()` | 构造 |
| `setItems(String...)` | 候选列表（null 元素 IAE） |
| `setItems(List&lt;T&gt;, Function&lt;T, String&gt;)` | 对象名单（W12-T2）：@ 交互按提炼名，getMentionedItems() 同序回对象本体；重复名字保留首个映射 |
| `getMentioned()` | 当前已提及**名字**名单 |
| `getMentionedItems()` | 当前已提及**对象**列表（W12-T2）：对象通道下与 getMentioned() 同序逐位对应；字符串模式（setItems(String...)）无对象映射——回**空列表** |
| `setEnabled(boolean)` | 启用 / 禁用（W12-T2 覆写级联内嵌文本区——AstForm.setFieldEnabled 真正生效） |
| `setSearchListener(BiConsumer&lt;String, Consumer&lt;List&lt;String&gt;&gt;&gt;)` | 远程检索监听（W12-T2，独占槽）：文本变化回调 (全文, sink)，sink 任意线程回填**候选池**（组件自行按 @ 查询词过滤；不回环；对象名册不变——回填候选池的子集/全量均不影响对象提及）；null 清除 |
| `addMentionListener(Consumer<List<String>>)` | 注册提及变更监听（A5 真追加弱引用多播，注册序触发；null 抛 IAE——A5 前为覆盖式单槽强持、null 清除） |
| `removeMentionListener(Consumer<List<String>>)` | 注销提及变更监听（A5；null/未注册无操作） |
| `setSubmitListener(Consumer<String>)` | 设置提交监听（W11，独占槽——重复 set 替换、null 清除）：Enter（弹层关）/ Ctrl+Enter 提交当前全文 |
| `addSubmitListener(Consumer<String>)` | 追加提交监听（W11，A5 多播，注册序触发；null 抛 IAE） |
| `removeSubmitListener(Consumer<String>)` | 注销提交监听（W11；null/未注册无操作） |
| `getText()` / `setText(String)` | 全文读写 |

自检：`java -ea -cp out org.swelement.ui.AstMentions`
