# MessageBox 消息盒子

简化版对话框：`AstMessageBox` 为纯静态门面——类型图标（28px 矢量）+ 正文消息的
弹层，只有 **alert（提示，单确定按钮）** 与 **confirm（确认，确定/取消双按钮）**
两种风格。底层直接构建在 [AstDialog](dialog.md) 之上（GlassPane 模态、Esc/Enter
键位、二次 show 清算等行为全部继承），标题与按钮文案随类型 i18n（zh/en）。

## 快速开始

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessageBox;

JFrame frame = new JFrame("库存");
frame.setSize(640, 420);
frame.setVisible(true);

// 提示：单个「确定」按钮，无需响应结果
AstMessageBox.alert(frame, AstMessageBox.MessageBoxType.ERROR, "出错了：批次号已存在");

// 确认：默认 QUESTION 类型，「确定 / 取消」双按钮
AstMessageBox.confirm(frame, "确定删除该工位？", new AstMessageBox.ConfirmCallback() {
    public void onConfirm() { /* 确认分支 */ }
});
```

`ConfirmCallback` 为函数式接口：`onConfirm()` 抽象、`onCancel()` 有 default 空实现
——只关心确认分支时可用 lambda；需要区分取消时覆写 `onCancel`。

```java
import javax.swing.JFrame;
import org.swelement.ui.AstMessageBox;

JFrame frame = new JFrame();
frame.setSize(640, 420);
frame.setVisible(true);

final int[] deleted = {0};
AstMessageBox.confirm(frame, AstMessageBox.MessageBoxType.WARNING, "删除后不可恢复",
        new AstMessageBox.ConfirmCallback() {
            public void onConfirm() { deleted[0]++; }
            public void onCancel() { /* 取消分支：无操作 */ }
        });
```

## 类型

`MessageBoxType` 决定图标与标题（标题走 i18n 资源包：信息 / 成功 / 警告 / 错误 /
「确认」）：

| 类型 | 说明 | 图标 |
|------|------|------|
| INFO | 信息（alert 省略类型时的默认） | info 灰色圆底 i |
| SUCCESS | 成功 | 绿色圆底对勾 |
| WARNING | 警告 | 黄色实心三角叹号 |
| ERROR | 错误 | 红色圆底叉号 |
| QUESTION | 询问（confirm 省略类型时的默认） | primary 圆底白色问号 |

## 结果回调口径

`confirm` 底层经 `AstDialog` 的结果码分发：`RESULT_OK`（确定按钮 / Enter）→
`onConfirm()`；`RESULT_CANCEL`（取消按钮 / 标题栏 × / Esc）→ `onCancel()`。
`alert` 忽略结果（任何关闭路径都只是关掉弹层）。参数守卫：owner/type/message/cb
为 null 抛 IAE。

## 方法总表

AstMessageBox 全部为静态成员，另有嵌套枚举
`MessageBoxType { INFO, SUCCESS, WARNING, ERROR, QUESTION }` 与回调接口
`ConfirmCallback`（`onConfirm()` 抽象 / `onCancel()` default）。

| 方法 | 说明 |
|---|---|
| `alert(Window, String)` | 提示框（INFO 类型，单「确定」按钮） |
| `alert(Window, MessageBoxType, String)` | 提示框（指定类型图标与标题） |
| `confirm(Window, String, ConfirmCallback)` | 确认框（QUESTION 类型，「确定/取消」双按钮；cb 为 null 抛 IAE） |
| `confirm(Window, MessageBoxType, String, ConfirmCallback)` | 确认框（指定类型） |
| `makeIconPanel(MessageBoxType)` | 类型图标面板组件（导出/自定义布局复用） |

## 相关组件

- [Dialog](dialog.md)——底层模态机制（自定义按钮文字、自定义内容区、结果码语义）；
- [Message](message.md) / [Notification](notification.md)——不需要用户响应的
  非模态反馈；
- [Alert](alert.md)——页面内嵌的非弹层警示条。

## V1 边界

- 按钮**文字不可定制**（固定 i18n「确定/取消」）、标题不可定制（按类型映射）——
  需要定制请直接用 `AstDialog.show` 六参重载；
- 无 prompt/输入型弹层（正文为纯文本，HTML 转义防注入）；
- 正文长文本按 360px 宽换行（HTML label），无滚动；
- alert 的 Esc 等价确认（单按钮形态退化为确认，见 [Dialog](dialog.md) 键位说明）。

自检：`java -ea -cp out org.swelement.ui.AstMessageBox`
