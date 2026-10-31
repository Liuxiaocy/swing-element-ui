# 第 7 章：聚合业务件

> ⏱ 20 分钟 · 先修：第 5 章

## 这章你将学到

- 24 个开箱即用的业务组件
- 工业场景全覆盖（监控/排产/安灯/点检/追溯）

---

## 场景对照

| 场景 | 组件 | 一行用法 |
|---|---|---|
| 设备监控 | `AstDeviceMonitorView` | `addDevice("CNC-01", DeviceStatus.RUNNING)` |
| 排产看板 | `AstScheduleBoard` | `setOrders(orders)` |
| 安灯看板 | `AstAndonBoard` | `raiseAlert(AlertLevel.RED, "OP40 停线")` |
| 设备点检 | `AstChecklistCard` | `addItem("润滑正常")` |
| 来料检验 | `AstIqcCard` | `setInfo(batchNo, supplier)` |
| 批次追溯 | `AstTraceabilityView` | `setTraceChain(steps)` |
| 刀具寿命 | `AstToolLifeView` | `addTool(toolItem)` |
| SPC 分析 | `AstSpcAnalysisPage` | `setData(values)` |
| 工单报工 | `AstWorkOrderReportPage` | `setWorkOrder(wo)` |
| 工作台壳 | `AstShellPage` | `addPage("监控", monitorPanel)` |

## 典型搭配

```
AstShellPage（工作台壳）
  ├── AstKpiBoard（指标墙）
  ├── AstDeviceMonitorView（设备监控）
  ├── AstScheduleBoard（排产）
  └── AstAndonBoard（安灯）
```

---

## 下一章

→ [第 8 章：主题定制](08-theming.md)
