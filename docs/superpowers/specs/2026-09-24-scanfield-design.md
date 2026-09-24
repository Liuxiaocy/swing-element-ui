# AstScanField 扫码输入设计（P2-E）

日期：2026-09-25
状态：生效中
来源：`docs/superpowers/plans/2026-09-23-mes-roadmap.md` P2-E（需求基线 spec §2.5：车间扫码是身份识别核心交互）
范围裁定：V1 = 扫码框单组件（自动聚焦/回车提交/连扫去重/提交后清空重聚焦/空码危险边框脉冲反馈）；位移式 shake V2（需容器协作）；蜂鸣/声光 V2。

## 1. 目标

扫码枪（键盘仿真：快速字符流 + Enter 结尾）的车间级输入框：连续作业零额外点击、同码误扫去重、空码视觉反馈——批次绑定、工位报工的核心交互。

## 2. 组件 API（`ui/AstScanField extends AstInput`）

```java
AstScanField scan = new AstScanField("扫描批次条码");
scan.setScanListener(code -> bindLot(code));     // 非空提交回调（EDT；trim 后）
scan.setDuplicateWindowMs(500);                  // 同码去重窗口（默认 500；0 = 关闭；负 → IAE）
scan.setAutoRefocus(true);                       // 提交后清空并重聚焦（默认 true）
```

- **提交**：WHEN_ANCESTOR_OF_FOCUSED_COMPONENT 的 ENTER 绑定（AstInput 为内嵌 field 包装容器——绑定挂包装层，内层 field 聚焦即触发；AstContextMenu/AstParetoChart 绑定先例）。提交 = trim 后非空 → 触发 listener + 清空 + （autoRefocus）重聚焦；**trim 后为空 → 不触发 listener，danger 边框脉冲反馈**。
- **连扫去重（Ruling-1 裁定：末码+时间窗即时判定）**：提交时与 `lastCode+lastMs` 比对——同码且距上次提交 < window → 抑制（不触发 listener、不清空？**裁定：仍清空并重聚焦**，操作员视角扫码已"接受"，仅业务回调去重）；不同码或超窗 → 正常提交。**Debouncer（延迟至安静期）语义不适合即时提交——roadmap"复用 Debouncer"修正为复用其时间窗思想，spec 落档**。
- **反馈**：空码提交 → danger 派生墨边框脉冲（Animator 三脉冲 ~450ms——动画走 Animator，禁私建 Timer）；`setScanListener(null)` 仅清除回调，组件仍可用。
- addNotify 时 autoRefocus → requestFocusInWindow（页面装配即待扫）。

## 3. 自检方案

- 绑定存在（WHEN_ANCESTOR InputMap）+ Action 直驱提交（Ruling 先例，P1-C③/P2-A 口径）。
- 合成提交序列：非空 → listener 收 trim 值 + 框已清空；同码 500ms 窗内二扫 → listener 计数不变；异码 → 计数变；窗口过后同码 → 计数变（有界轮询）。
- 空码提交 → 无 listener 触发 + 脉冲激活（Animator 运行中断言）且 ~600ms 后静止（有界轮询）。
- autoRefocus：addNotify 后 isFocusOwner 不可断言（离屏）——断言 setAutoRefocus(false) 时提交后不清空? 不——**断言契约 = 提交后 setText("")；重聚焦以绑定/焦点请求代码在位 + 真窗路径报告说明**（离屏焦点不可断言，沿用 P1-C③ 环境守卫口径）。
- 对比度：脉冲边框 danger 派生墨 vs 组件底 ≥3:1 双主题；placeholder 色 ≥4.5（AstInput 既有，不重复断）。

## 4. 明确不做（V2+）

位移式 shake（需容器协作）、蜂鸣/声光反馈、前置条件联动（如工位登录后才接受扫码）、多码缓冲队列、扫码枪前缀/后缀配置解析。

## 5. 构建集成

一个新文件 → build.bat/run-checks.bat 挂项 /135→/136（python 重编号）。i18n：组件无库内文案（placeholder 业务提供），零新增键。
