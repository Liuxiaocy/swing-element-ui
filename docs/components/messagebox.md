# MessageBox 消息盒子

简化版对话框：`AstMessageBox` 为纯静态门面——类型图标（28px 矢量）+ 正文消息的弹层，
只有 alert（提示，单确定按钮）与 confirm（确认，确定 / 取消双按钮）两种风格。底层
构建在 AstDialog 之上：GlassPane 模态、Esc / Enter 键位、二次 show 清算等行为全部
继承；标题与按钮文案随类型走 i18n（zh / en）。

## 基本用法

alert 用于无需响应的提示，confirm 用于需要用户确认的操作。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessageBox;

JFrame frame = new JFrame("库存");
frame.setSize(640, 420);
frame.setVisible(true);

// 提示：单「确定」按钮，不关心结果
AstMessageBox.alert(frame, AstMessageBox.MessageBoxType.ERROR, "批次号已存在");

// 确认：QUESTION 类型，「确定 / 取消」双按钮
AstMessageBox.confirm(frame, "确定删除该工位？", new AstMessageBox.ConfirmCallback() { public void onConfirm() { /* 确认分支 */ } });
```

## 回调口径

`ConfirmCallback` 接口：`onConfirm()` 抽象、`onCancel()` 有 default 空实现——只关心
确认分支时实现 onConfirm 即可，需要区分取消时再覆写 onCancel。底层经 AstDialog 结果
码分发：RESULT_OK（确定按钮 / Enter）→ onConfirm，RESULT_CANCEL（取消 / × / Esc）→
onCancel；alert 忽略任何关闭结果。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessageBox;

JFrame frame = new JFrame();
frame.setSize(640, 420);
frame.setVisible(true);

AstMessageBox.confirm(frame, AstMessageBox.MessageBoxType.WARNING, "删除后不可恢复", new AstMessageBox.ConfirmCallback() {
    public void onConfirm() { /* 执行删除 */ }
    public void onCancel() { /* 取消分支 */ }
});
```

## 类型

`MessageBoxType` 决定图标与标题（标题走 i18n 资源包：信息 / 成功 / 警告 / 错误 /
确认）：

| 类型 | 说明 | 图标 |
|------|------|------|
| INFO | 信息（alert 省略类型时的默认） | 灰色圆底 i |
| SUCCESS | 成功 | 绿色圆底对勾 |
| WARNING | 警告 | 黄色实心三角叹号 |
| ERROR | 错误 | 红色圆底叉号 |
| QUESTION | 询问（confirm 省略类型时的默认） | 主色圆底问号 |

## MessageBox 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| type | 消息类型（决定图标与标题） | MessageBoxType | INFO / SUCCESS / WARNING / ERROR / QUESTION | alert → INFO；confirm → QUESTION |
| message | 正文消息 | String | HTML 转义防注入；按 360px 宽换行 | —（必填） |

owner / type / message / cb 为 null 均抛 IllegalArgumentException。按钮与标题文案不可
定制——需要定制时直接使用 AstDialog 的六参 show。

## MessageBox 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| alert | 提示框（INFO 类型，单「确定」按钮） | Window owner, String message | void |
| alert | 提示框（指定类型图标与标题） | Window owner, MessageBoxType type, String message | void |
| confirm | 确认框（QUESTION 类型，双按钮） | Window owner, String message, ConfirmCallback cb | void |
| confirm | 确认框（指定类型） | Window owner, MessageBoxType type, String message, ConfirmCallback cb | void |
| makeIconPanel | 类型图标面板（导出 / 自定义布局复用） | MessageBoxType t | JComponent |
| prompt | 输入式消息框（W14-T5，QUESTION 类型 + 空初始值；确定携输入文本，取消/×/Esc 走 onCancel〔default 空实现〕） | Window owner, String message, PromptCallback cb | void |
| prompt | 输入式消息框（W14-T5，QUESTION + 初始值；null 按空串） | Window owner, String message, String inputValue, PromptCallback cb | void |
| prompt | 输入式消息框（W14-T5 全参：标题/图标随 type 派生——不带独立 title 参，复用 confirm 卡片形态） | Window owner, MessageBoxType type, String message, String inputValue, PromptCallback cb | void |

`AstDialog.close(owner)` 可编程式关闭当前消息框（A3）——消息框即 AstDialog 卡片。

自检：java -ea -cp out org.swelement.ui.AstMessageBox

## prompt 输入式消息框（W14-T5）

`prompt(...)`（ElMessageBox.prompt 对应物）：**复用 confirm 卡片形态**（标题/图标随 type 派生——不带独立 title 参；正文与输入框组装共用 buildBody，正文下挂 `AstInput`）。三参 `prompt(owner, message, cb)`（QUESTION + 空初始值）/ 四参 `prompt(owner, message, inputValue, cb)` / 全参 `prompt(owner, type, message, inputValue, cb)`。确定 → `PromptCallback.onConfirm(输入框当前文本)`（非 null 可为空串——V1 不做校验）；取消 / × / Esc → `onCancel()`（default 空实现可省）。owner / type / message / cb 为 null 抛 IAE。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessageBox;

JFrame frame = new JFrame();
AstMessageBox.prompt(frame, "请输入新批次号", "W1024", new AstMessageBox.PromptCallback() {
    public void onConfirm(String inputValue) {
        System.out.println("新批次号 " + inputValue);   // 确定按钮：携带输入框当前文本
    }
    // onCancel() default 空实现（取消 / × / Esc 路径）
});
```
