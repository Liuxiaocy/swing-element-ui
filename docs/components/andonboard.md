# AndonBoard 安灯看板

组合层（`org.swelement.composite` 包）：**安灯看板**——新场景件（批十七），工位异常呼叫（设备故障/质量异常/物料短缺/求助）的状态流转面板：统计头（四状态计数）+ 呼叫行列表（类型/状态双 tag + 行内响应/解决/升级）+ 流转 API（非法迁移拒绝）。聚合：壳 = AstCard、标签 = AstTag、空态 = AstEmpty。

## 快速开始

```java
import org.swelement.composite.AstAndonBoard;
import org.swelement.composite.AstAndonBoard.CallType;

AstAndonBoard board = new AstAndonBoard("一号产线 安灯");
board.setCalls(
        new AstAndonBoard.AndonCall(CallType.EQUIPMENT, "T3").line("L1")
                .reporter("张三").time("14:02").description("主轴异响"),
        new AstAndonBoard.AndonCall(CallType.MATERIAL, "T5").line("L1"));
```

## 流转与回调

```java
import org.swelement.composite.AstAndonBoard;

AstAndonBoard board = new AstAndonBoard("产线安灯");
AstAndonBoard.AndonCall call = new AstAndonBoard.AndonCall(CallType.QUALITY, "T4");
board.setCalls(call);
board.setOnCallChanged(new AstAndonBoard.CallListener() {
    public void onCallChanged(AstAndonBoard.AndonCall c,
            AstAndonBoard.CallStatus from, AstAndonBoard.CallStatus to) {
        System.out.println("persist: " + c);   // 持久化归业务
    }
});
board.respond(call, "王工");   // OPEN→RESPONDING（合法迁移；false = 非法/面板外）
board.resolve(call);           // RESPONDING→RESOLVED
board.escalate(call);          // OPEN/RESPONDING→ESCALATED
int open = board.getCountByStatus(AstAndonBoard.CallStatus.OPEN);
```

流转矩阵：OPEN→RESPONDING/ESCALATED；RESPONDING→RESOLVED/ESCALATED；RESOLVED/ESCALATED 终态。非法迁移返回 false、不回调。行内操作钮按状态显隐：OPEN=[响应][升级]、RESPONDING=[解决][升级]、终态无钮。

## 过滤视图

```java
import org.swelement.composite.AstAndonBoard;

AstAndonBoard board = new AstAndonBoard("产线安灯");
board.statusFilter(AstAndonBoard.CallStatus.OPEN);              // 行区仅待响应
board.statusFilter((AstAndonBoard.CallStatus[]) null);          // 清过滤（全量）
```

统计头恒全量口径；过滤仅影响行视图。

## 边界（V1）

- 无分页（实时少量场景，纵向滚动）；无内建发起表单（业务写入）；升级为手动 API（无自动超时升级）。

## 自检

`java -ea -cp out org.swelement.composite.AstAndonBoard`——构造/AndonCall IAE/setCalls 统计计数/行装配与按钮显隐/流转矩阵合法三路（回调序列断言）+ 非法六路拒绝（含面板外/响应人空）/响应人落位/过滤视图往返/空态/双主题渲染烟雾。

## 增量更新（W7 批次 B）

`addCall(AndonCall c)` 追加一条呼叫：

- null IAE 与 setCalls 同源；重复实例静默丢弃（一行镜像双计是身份语义冲突）；
- 统计头同步、新行按当前过滤视图入列；**程序灌入 ≠ 状态迁移——不触发 onCallChanged**
  （该回调为流转矩阵专属；与 Transfer.setData 同口径）。

```java
import org.swelement.composite.AstAndonBoard;

AstAndonBoard board = new AstAndonBoard("一号产线安灯");
board.addCall(new AstAndonBoard.AndonCall(AstAndonBoard.CallType.MATERIAL, "T7")
        .line("L1").reporter("李四").time("14:45"));   // 入列+统计刷新；onCallChanged 不触发
```
