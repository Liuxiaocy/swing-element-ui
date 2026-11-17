# Markdown 渲染器

零依赖 markdown 富文本渲染（AI 组件族 2/4）：LLM 回复的常用 markdown 子集 → Swing 富文本展示，JTextPane + StyledDocument 组合实现（自动换行、可选中文本），明暗主题全量映射 token。

## 基本用法

`setMarkdown(String)` 设置原文并渲染（任意线程可调，内部自动落 EDT）；`null` 清空。

```java
import org.swelement.ui.AstMarkdown;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstMarkdown md = new AstMarkdown();
content.add(md);

md.setMarkdown("# 回答标题\n\n这是助手的回复正文，支持 **粗体** 与 *斜体*。");
```

## 支持的语法子集

| 语法 | 渲染样式 |
|------|----------|
| `#` ~ `######` | 标题：textPrimary 粗体，字号 = 基础字号 + 档（h1=+2 / h2=+1 / h3~h6=+0） |
| 段落 | textRegular，连续行以空格合并（软换行），空行分段 |
| `**粗**` / `*斜*` | 粗体 / 斜体（未配对标记按字面量保留） |
| `` `行内码` `` | primary 前景 + fillLight 底、等宽字体 |
| `[文字]（url）` | primary 前景 + 下划线（v1 仅样式，无点击回调，URL 不入模型） |
| ` ```围栏``` ` | 代码块：fillLight 段落底 + 等宽字体，缩进保留，未闭合容忍 |
| `-` / `*` | 无序列表：`• ` 标记 + 左缩进，连续项合并为一组 |
| `1.` | 有序列表：原编号标记 + 左缩进 |
| `>` | 引用：borderBase 左条 + 左缩进 spaceMd + textRegular |
| `---` | 分隔线：borderBase 水平线 |

```java
import org.swelement.ui.AstMarkdown;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstMarkdown md = new AstMarkdown();
content.add(md);

md.setMarkdown("- 列表甲\n- 列表乙\n\n> 引用一行\n\n---\n\n```java\nint x = 1;\n```");
int blocks = md.getBlockCount();   // 4：无序组 / 引用 / 分隔线 / 代码块
```

## 换文与清空

`getMarkdown()` 取回原文（null 输入归一为空串）；`getBlockCount()` 返回顶层块数（连续列表项合并为一个组块）。

```java
import org.swelement.ui.AstMarkdown;
import javax.swing.JPanel;

JPanel content = new JPanel();
AstMarkdown md = new AstMarkdown();
content.add(md);

md.setMarkdown("# 一\n\n正文一");
md.setMarkdown("# 二\n\n正文二\n\n- 项");   // 整体替换重渲
md.setMarkdown(null);                        // 清空：getBlockCount()==0
```

## Markdown 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| setMarkdown | 设置 markdown 原文并重渲（null 视为空串清空；任意线程可调） | String | — |
| getMarkdown | 获取当前原文（线程安全读） | — | String |
| getBlockCount | 顶层块数（标题/段落/代码块/列表组/引用/分隔线各计一） | — | int |

## 设计说明

- 技术路线：组合原生 `JTextPane`（只读、透明底、StyledEditorKit 默认换行），不引入自定义 EditorKit 与第三方库。
- 解析器：块级逐行状态机（围栏/标题/列表/引用/HR/空行分组）+ 内联单遍扫描（`**` `*` `` ` `` `[` 四 token，未配对按字面量保留）——MiniJson 同款手写哲学。
- 等宽字体：主题暂无 mono token，取 JDK `Font.MONOSPACED` 常量族（非硬编码族名），字号取 fontBase 档。
- primary 作前景（行内码/链接）经 `ensureContrastMemo` 对所在底派生到 WCAG AA；dark 主题原生达标、逐位不变。
- 主题热切自动全量重渲（原文重放）；`removeNotify()` 摘除主题监听（出层零开销），重挂即恢复；`dispose()` 终态后重挂不复活。
- v1 语法子集裁定：不做表格/图片/嵌套列表/HTML/链接点击回调（spec 2026-11-02 AI 组件族）。

## 流式追加与链接回调（W15-T2）

`appendMarkdown(String chunk)` 流式追加（任意线程可调，内部落 EDT）：原文累计整体重解析、
与已渲染块序列求最长稳定前缀，仅从首个差异块起截断重写——**文档对象不换装**
（`getStyledDocument()` 引用恒定），已渲染样式/链接属性保留；null/空分片 no-op；
`getMarkdown()` 返回累计原文。`addLinkListener(Consumer<String>)` 链接点击回调（收**链接
文本**，URL 不入模型；异常监听器隔离留痕；null 抛 IAE）。A5 持有纪律：匿名 lambda 需保持
外部引用。

```java
import org.swelement.ui.AstMarkdown;
import java.util.function.Consumer;

AstMarkdown md = new AstMarkdown();
md.setMarkdown("# 标题");
md.appendMarkdown("\n\n- 列表项");            // 增量合入：文档对象身份恒定不重建
String text = md.getMarkdown();                 // -> "# 标题\n\n- 列表项"（累计原文）

final Consumer<String> onLink = new Consumer<String>() {
    public void accept(String linkText) { /* 收链接文本（URL 不入模型） */ }
};
md.addLinkListener(onLink);                     // onLink 须保持外部引用（A5 弱引用纪律）
