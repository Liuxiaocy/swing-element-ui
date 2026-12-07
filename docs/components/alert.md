# Alert 提示

用于展示重要的提示信息。

## 基本用法

4 种类型的提示。

![基本用法](../screenshots/alert-default.png)

```java
import org.swelement.ui.AstAlert;

// 成功提示
AstAlert successAlert = new AstAlert(AstAlert.SUCCESS, "成功提示", null, false);

// 警告提示
AstAlert warningAlert = new AstAlert(AstAlert.WARNING, "警告提示", null, false);

// 信息提示
AstAlert infoAlert = new AstAlert(AstAlert.INFO, "信息提示", null, false);

// 错误提示
AstAlert errorAlert = new AstAlert(AstAlert.ERROR, "错误提示", null, false);
```

## 带描述信息

包含标题和描述的完整提示。

![带描述信息](../screenshots/alert-desc.png)

```java
import org.swelement.ui.AstAlert;

// 带描述的成功提示
AstAlert successWithDesc = new AstAlert(AstAlert.SUCCESS, "成功提示", "这是一段描述信息", false);

// 带描述的警告提示
AstAlert warningWithDesc = new AstAlert(AstAlert.WARNING, "警告提示", "这是一段描述信息", false);
```

## 可关闭提示

点击关闭按钮可以关闭提示。

![可关闭提示](../screenshots/alert-closable.png)

```java
import org.swelement.ui.AstAlert;

// 可关闭的提示
AstAlert closableAlert = new AstAlert(AstAlert.SUCCESS, "成功提示", "这是一段描述信息", true);
closableAlert.close(() -> {
    System.out.println("提示已关闭");
});
```

## Alert 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| type | 提示类型 | int | SUCCESS / WARNING / INFO / ERROR | SUCCESS |
| title | 标题 | String | — | — |
| desc | 描述信息 | String | — | null |
| closable | 是否可关闭 | boolean | — | false |

## Alert 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| close | 关闭提示 | Runnable onClosed | void |
| addCloseListener | 注册 × 关闭通知（W14-T5 多播，监听器由组件强引用持有；**行为变化**：× 为独立通知通路——程序 close 不通知；null 抛 IAE） | Runnable l | void |
| removeCloseListener | 注销关闭通知（未注册过 no-op） | Runnable l | void |

## 关闭通知（W14-T5）

`addCloseListener(Runnable)` / `removeCloseListener(Runnable)`（多播，监听器由组件强引用持有；add(null) 抛 IAE；单监听异常隔离留痕 `[AstAlert] close listener threw: ...` 不阻断）：**× 点击独立通知通路**——**行为变化（随 W14 CHANGELOG 声明）**：原实现 × 硬编码 `close(() -> {})` 会把程序回调覆盖清空（程序 `close(myCb)` 退场动画进行中点 × → myCb 永不执行），现改为广播 closeListener + 不触碰 `onClosed`；已在关闭流程时 × 由「重启退场动画 + 覆盖回调」改为 no-op（closing 守卫）。程序 `close(Runnable)` **不发** × 通知——两通路互不串扰。监听器由组件强引用持有，匿名 lambda 可以直接传入。短命对象监听长命组件时，在销毁时调用 `remove`。

```java
import org.swelement.ui.AstAlert;

AstAlert alert = new AstAlert(AstAlert.Type.WARNING, "后台同步中", "同步进行中", true);   // closable=true
final Runnable onClose = new Runnable() {
    public void run() { System.out.println("用户点了 ×"); }   // × 通知通路（程序 close 不触发）
};
alert.addCloseListener(onClose);
```
