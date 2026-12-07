# 第 9 章：高级功能

> ⏱ 20 分钟 · 先修：第 3 章

## 这章你将学到

- CommandPalette（Ctrl+K）
- AstBindings 属性绑定
- i18n 国际化
- ReportExporter 无头报表

---

## 9.1 CommandPalette

```java
AstCommandPalette palette = new AstCommandPalette();
palette.register("nav.monitor", "设备监控", "Device monitor", () -> gotoPage("monitor"));
palette.register("act.export", "导出当前页", "Export", this::exportCurrent);
palette.setHotKey(KeyStroke.getKeyStroke("control K"));
frame.getLayeredPane().add(palette, JLayeredPane.DEFAULT_LAYER);
palette.setBounds(0, 0, 1, 1);
```

按 `Ctrl+K` → 键入过滤 → ↑↓ 选择 → Enter 执行。

## 9.2 AstBindings

```java
// 单向（组件 → Map）
Map<String, String> model = new HashMap<>();
AstBindings.bind(input, model, "deviceCode");

// 双向（两组件互相同步）
AstBindings.bindBidirectional(input1, input2);

// 表单级聚合
Map<String, String> snapshot = AstBindings.aggregate(fields);
AstBindings.disaggregate(fields, snapshot);
```

## 9.3 i18n

```java
AstMessages.setLocale(Locale.ENGLISH);
// 全库文案自动切换（已渲染组件自动刷新）
```

## 9.4 无头报表

```java
ReportExporter.exportPNG(crudPage, new File("daily.png"), 2);
// 深布局 + 滚动面板展开 + 高分辨率 PNG
```

## 9.5 AI 组件族（1.11.0）

桌面应用接入本地 AI（llama.cpp 等）的四个高频件：

```java
import org.swelement.ui.AstTypewriter;
import org.swelement.ui.AstMarkdown;
import org.swelement.ui.AstChatList;
import org.swelement.ui.AstModelStatus;

// 流式打字机：LLM 逐 token 上屏（任意线程可调 append）
AstTypewriter tw = new AstTypewriter();
tw.append("你"); tw.append("好"); tw.complete();          // complete 停光标

// markdown 渲染：AI 输出几乎都是 markdown
AstMarkdown md = new AstMarkdown();
md.setMarkdown("## 标题
- 列表
- **粗体**");

// chat 气泡列表：流式期间纯文本即时上屏，endStreaming 一次终渲 markdown
AstChatList chat = new AstChatList();
chat.addMessage(AstChatList.Role.USER, "解释一下");
chat.beginStreaming();
chat.appendStreaming("因为");       // 工作线程直调（EDT 内部落位）
chat.endStreaming();

// 推理状态指示器：THINKING → STREAMING → DONE
AstModelStatus st = new AstModelStatus();
st.setState(AstModelStatus.State.THINKING);
st.setState(AstModelStatus.State.STREAMING);
st.updateTokens(128);               // 自动算 tok/s 与耗时
st.setState(AstModelStatus.State.DONE);
```

## 9.6 弹层与杂项增补（2026-11 各批）

**模态内弹层不再被遮挡**（2026-11-04 根因修复）：AstDialog/Drawer/MessageBox 内的
Select 下拉 / DatePicker 日历 / ColorPicker 面板等全部 AnimatedPopup 系弹层自动浮在
模态卡之上（挂载面模态感知，零调用方代码）。

**基础件功能 API**（批二/批三）：

| 组件 | 新 API |
|---|---|
| AstCheckbox / AstSwitch | `addChangeListener(Consumer<Boolean>)`——开关即时联动 |
| AstTree | `findNode(Predicate)` / `findNodeByUserObject` / `getNodeByPath("a","ab")` / `scrollToNode(n)` / `setNodeColor(n, color)` / `checkAll()` / `uncheckAll()` |
| AstCollapse | `expandAll()` / `collapseAll()` |
| AstNotification | `dismissAll()`——一键清全部通知卡 |
| AstTabs | `setTabEnabled(i, b)`——灰显禁点 |
| AstDescriptions | `setValue(label, value)`——单字段热更免重建 |
| AstIcon | 112 型（AI/Agent 组 10 型 + 通用补充 15 型）；任意型 `setSpinEnabled(true)` 旋转 / `setPulseEnabled(true)` 呼吸 |

```java
import org.swelement.ui.AstSwitch;
import java.util.function.Consumer;

AstSwitch sw = new AstSwitch();
Consumer<Boolean> on = v -> System.out.println("开关=" + v);   // 监听器由组件强引用持有，可直接传入
sw.addChangeListener(on);
sw.setSelected(true);
```

---


### 深入阅读

- 弹层（9.6 模态弹层）→ [弹层生命周期](../deep-dive/popup.md)
- AI 组件族背后的编辑覆盖层与 fullView 机制 → [表格内核](../deep-dive/table-internals.md)

---


---

## 下一章

→ [第 10 章：🔧 扩展指南](10-custom-component.md)——如何造新组件
