# W2-5 N2 实时数据契约 设计（精简 spec）

日期：2026-10-26 · 状态：已实现

## N2-1 AstCrudPage.setRefreshInterval(int seconds)
- 仅 loader 模式；到期 reload 当前页（世代号守卫同手动装载）；
- **可见性门控**（perf-idle）：isShowing()==false 跳过本轮，回显自然恢复；
- dispose 终局停表（onDispose）；负值 IAE；0=关。DataLoader 接口不动（刷新属消费方职责）。

## N2-2 AstTable.setRowFlashOnUpdate(boolean)（默认关）
- setRows 时对**同长度**差异行（Arrays 逐列 equals）发起闪示；行数变化不闪（V1 边界）；
- 渐隐 = 行底向 primaryFillTint 线性回落（lerp 0.9×frac），文字墨色随实效底派生链联动（AA 自动保持）；
- 时长 token：`Theme.getRowFlashMs()` default 2000（default method，双主题零改动）；
- 驱动：一次性 Animator（完成自释放 + 清集）；memo 逃逸：闪示期间行底 memo 旁路（瞬态）。

## 自检与 REV
CrudPage（周期装载/隐藏门控/停表）+ AstTable（差异行恰一/到期自清/边界/开关即时清）；
REV-N2 中和发起守卫 → size=0 断言咬合。
