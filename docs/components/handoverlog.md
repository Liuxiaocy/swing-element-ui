# HandoverLog 交接班日志

组合层（`org.swelement.composite` 包）：**交接班日志**——新场景件（批十八），两段式：① 待办移交（跨班次核心：未完成项 checkbox 行，勾选即完成置灰；同一待办滚入第 N 班加「第 N 班」WARNING 警示）；② 交接记录（交班→接班信息行 + 确认流转：待确认→已确认落确认人）。聚合：壳 = AstCard、勾选 = AstCheckbox、标签 = AstTag、空态 = AstEmpty。

## 快速开始

```java
import org.swelement.composite.AstHandoverLog;

AstHandoverLog log = new AstHandoverLog("一号产线 交接班");
log.setTodos(
        new AstHandoverLog.TodoItem("T3 设备点检未完成").carried(2),   // 第 2 班警示
        new AstHandoverLog.TodoItem("补录 WO-2210 报工"));
log.setEntries(
        new AstHandoverLog.HandoverEntry("早班 A").toShift("中班 B")
                .from("张三").to("李四").time("14:00").note("3# 机换刀后需首件检"));
```

## 流转与回调

```java
import org.swelement.composite.AstHandoverLog;

AstHandoverLog log = new AstHandoverLog("交接班");
AstHandoverLog.TodoItem todo = new AstHandoverLog.TodoItem("首件检");
AstHandoverLog.HandoverEntry entry = new AstHandoverLog.HandoverEntry("早班 A").to("李四");
log.setTodos(todo);
log.setEntries(entry);
log.setOnTodoCompleted(new AstHandoverLog.TodoListener() {
    public void onTodoCompleted(AstHandoverLog.TodoItem t) { System.out.println("persist: " + t); }
});
log.setOnConfirmed(new AstHandoverLog.ConfirmListener() {
    public void onConfirmed(AstHandoverLog.HandoverEntry e, String by) { System.out.println("persist: " + e); }
});
log.completeTodo(todo);        // 未完成→完成（行内勾选框同路）；已完成/池外 false
log.confirm(entry, "李四");     // 待确认→已确认落确认人；已确认/池外/空人 false
int open = log.getOpenTodoCount();
```

合法流转仅两条；其余（重复完成、重复确认、空确认人、面板外实例）返回 false、不回调、不变更。行内待确认记录自带「确认」钮（默认以接班人确认）。

## 边界（V1）

- 无内建新建交接表单（业务写入 setEntries/setTodos）；滚班由业务改 carried 后重灌（组件只展示警示）；无分页（纵向滚动）。

## 自检

`java -ea -cp out org.swelement.composite.AstHandoverLog`——构造/Item·Entry IAE 与 carried 归一/两段装配/待办完成（API + 勾选同路 + 二次拒绝 + 池外拒绝 + 回调序列）/未完成计数/carried≥2 警示单 tag/交接确认（合法 + 三路拒绝 + 默认接班人 + 计数刷新）/双段空态/双主题渲染烟雾。

## 增量更新（W7 批次 B）

`addEntry(HandoverEntry e)` 追加一条交接记录：

- null / 重复实例 IAE（setEntries 同口径）；记录入列后交接区**滚动到底**——新记录即时
  可见（无显示视口时为 no-op）；
- 程序灌入不触发 onConfirmed（确认流转回调专属）。

```java
import org.swelement.composite.AstHandoverLog;

AstHandoverLog log = new AstHandoverLog("一号产线交接班");
log.addEntry(new AstHandoverLog.HandoverEntry("夜班 C")
        .toShift("早班 A").from("王五").to("张三").time("22:00")
        .note("夜班巡检 2 次"));   // 入列滚动到底；onConfirmed 不触发
```
