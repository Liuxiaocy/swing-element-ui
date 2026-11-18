# ApprovalView 审批视图

组合层（`org.swelement.composite` 包）：**审批视图**——新场景件（批十六），工厂高频的报工/变更/放行审批三合一：状态徽标 + 记录时间线 + 操作区。聚合既有件：壳 = AstCard（头部状态徽标 AstTag）、记录 = AstTimeline（动作→节点色映射）、操作区 = AstTextArea 意见 + 同意/驳回双钮。

## 快速开始

```java
import org.swelement.composite.AstApprovalView;
import org.swelement.composite.AstApprovalView.Action;
import org.swelement.composite.AstApprovalView.Status;

AstApprovalView view = new AstApprovalView("WO-2211 报工审批");
view.setRecords(
        new AstApprovalView.ApprovalRecord("张三").action(Action.SUBMITTED).time("10-06 09:12"),
        new AstApprovalView.ApprovalRecord("李四").action(Action.APPROVED)
                .time("10-06 10:01").comment("数量核对无误"));
```

## 操作区与回调语义

```java
import org.swelement.composite.AstApprovalView;

AstApprovalView view = new AstApprovalView("变更审批");
view.setRejectCommentRequired(true);   // 驳回必填意见（默认 true；空意见点击 → 红字提示不回调）
view.setOnAction(new AstApprovalView.ActionListener() {
    public void onAction(boolean approved, String comment) {
        dao.save(approved, comment);
        view.setStatus(approved ? AstApprovalView.Status.APPROVED   // 业务驱动状态
                                : AstApprovalView.Status.REJECTED);
    }
});
String comment = view.getComment();    // 意见直取
```

操作区仅 PENDING 且 `setActionsEnabled(true)`（默认）时显示；点击后组件**不自动**改状态/追加记录——setStatus/setRecords 归业务（持久化语义），组件负责呈现与门禁校验。

## 动作与状态

- 动作 → 时间线节点色：SUBMITTED=PRIMARY / APPROVED=SUCCESS / REJECTED=DANGER / RETURNED=WARNING / TRANSFERRED=INFO；节点标题 = 「审批人 动作名」，描述 = 意见，时间戳 = time。
- 状态徽标：PENDING=WARNING「待审批」/ APPROVED=SUCCESS「已通过」/ REJECTED=DANGER「已驳回」。

## 记录读回（W11）

`getRecords()`：时间线记录快照（防御性副本；`setRecords(...)` 后等值读回）。

```java
import org.swelement.composite.AstApprovalView;

AstApprovalView view = new AstApprovalView("变更审批");
view.setRecords(new AstApprovalView.ApprovalRecord("张三"),
        new AstApprovalView.ApprovalRecord("李四"));
int n = view.getRecords().size();   // → 2（防御性快照；清外部副本不伤内部）
```

## 边界（V1）

- 时间为字符串口径（不解析/排序）；无转交按钮（TRANSFERRED 仅历史枚举）；无会签/多级编排。

## 自检

`java -ea -cp out org.swelement.composite.AstApprovalView`——构造/ApprovalRecord IAE 与 null 归一/时间线装配/状态徽标三态与操作区显隐矩阵/驳回门禁（空意见红字不回调 → 填意见回调 → 关必填直通）/同意带意见回调/getComment 直取/业务置状态后操作区隐藏/双主题渲染烟雾。

## 记录增量与意见写口（W17-T3）

`addRecord(ApprovalRecord)`——`setRecords` 全量替换外的**末尾追加**，时间线立即同步渲染
（null IAE 与全量口同口径）。`setComment(String)`——`getComment()` 读口对称面：预填默认
意见/回显草稿（与用户键入同路，后续同意/驳回按当前输入框值回调；null 归一空串）。

```java
import org.swelement.composite.AstApprovalView;
import org.swelement.composite.AstApprovalView.Action;

AstApprovalView view = new AstApprovalView("WO-2211 报工审批");
view.setRecords(new AstApprovalView.ApprovalRecord("张三"));
view.addRecord(new AstApprovalView.ApprovalRecord("李四")
        .action(Action.TRANSFERRED).time("10-06 13:05"));
int n = view.getRecordCount();   // -> 2（时间线同步渲染）
view.setComment("请核对工时与数量后通过");
String draft = view.getComment();   // -> 预填草稿（后续同意/驳回按当前输入框值回调）
view.setComment(null);
String cleared = view.getComment(); // -> ""（null 归一空串）
```

自检：`java -ea -cp out org.swelement.composite.AstApprovalView`
