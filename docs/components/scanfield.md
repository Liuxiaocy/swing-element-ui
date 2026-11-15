# ScanField 扫码输入框

扫码枪（键盘仿真：快速字符流 + Enter 结尾）的车间级输入框（P2-E）：连续作业
**零额外点击**、同码误扫**去重**、空码**视觉反馈**——批次绑定、工位报工的核心交互。
继承 AstInput（包装容器 + 内嵌文本域），在其上叠加扫码语义；占位提示、前后缀、
清空按钮等输入框既有能力全部沿用（见 [Input](input.md)）。

```java
import org.swelement.ui.AstScanField;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

AstScanField scan = new AstScanField("扫描批次条码");   // 构造即装 ENTER 提交绑定
final List<String> boundLots = new ArrayList<String>();
Consumer<String> onScan = code -> boundLots.add(code);   // 强引用持有（弱引用多播）
scan.addScanListener(onScan);                            // 非空提交回调（EDT；收 trim 后码）——MES 绑定批次
scan.setDuplicateWindowMs(500);                          // 同码去重窗口：默认 500ms；0 = 关闭；负值抛 IAE（消息附值）
scan.setAutoRefocus(true);                               // 提交后清空并重聚焦内层文本域（默认 true）
```

## 提交机制

ENTER 提交绑定挂**包装层** `WHEN_ANCESTOR_OF_FOCUSED_COMPONENT`——焦点宿主是
内层文本域，按键沿祖先链解析到本绑定（内层文本域的 Enter 绑定只在注册了回车提交监听时
才接管 Enter；ScanField 不开放该通道，故按键必达本绑定）。扫码枪回车即触发：

- **trim 后非空** → 触发监听器（EDT 上回调，收 trim 后码）→ 清空 →
  （autoRefocus）重聚焦内层文本域——下一枪即扫即用；
- **trim 后为空** → 不触发监听器、不清空，danger 派生墨边框三峰脉冲反馈
  （Animator 驱动 150ms×3 ≈ 450ms 后复位；派生墨 `ensureContrast(danger,
  fillBase, 3.0)`，双主题对底 ≥3:1）；
- `addNotify` 时（autoRefocus）即请求内层文本域焦点——页面装配即待扫。

## 连扫去重（Ruling-1：末码 + 时间窗即时判定）

提交时与 `lastCode + lastMs` 比对——**同码且距上次提交 < 窗口**（默认 500ms）→
抑制业务回调，但**仍清空 + 重聚焦**（操作员视角扫码已"接受"，仅业务回调去重）；
不同码或超窗 → 正常提交。**不是 Debouncer**：延迟至安静期的语义不适合即时提交
（设计文档 §2 修正：只复用其时间窗思想）。连扫更快的工位可调大窗口，
重复码本身是有效输入的场合置 0 关闭：

```java
import org.swelement.ui.AstScanField;

AstScanField fastGun = new AstScanField("快速连扫工位");
fastGun.setDuplicateWindowMs(1000);   // 枪速快、防误扫要求高 → 调大窗口
fastGun.setDuplicateWindowMs(0);      // 0 = 关闭去重（同码重复回调）
```

## 焦点拉回（A1）

`getFocusTarget()` 公开焦点目标——内层文本域（扫码枪字符的实际落点；autoRefocus、addNotify
待扫、提交后重聚焦都经它）；`refocus()` 等价 `getFocusTarget().requestFocusInWindow()`，用于
弹窗确认、按钮操作等打断后编程拉回扫码框，下一枪即扫即用（窗口不可见/未挂载时无操作）。焦点五件套
继承 AstInput：`requestFocusInWindow()` 等转发内层文本域，外层非 Tab 停靠点，点击装饰区即进入输入。

```java
import javax.swing.JComponent;
import org.swelement.ui.AstScanField;

AstScanField station = new AstScanField("扫描工单号");
java.util.function.Consumer<String> onReport = code -> System.out.println("报工: " + code);   // 强引用持有（弱引用多播）
station.addScanListener(onReport);
JComponent target = station.getFocusTarget();   // 内层文本域（扫码枪字符落点）
station.refocus();                              // 弹窗/按钮操作后拉回扫码框
```

### signalError 异常信号（W12-T1）

`signalError()` 公开触发与空码提交同款的视觉反馈：danger 派生墨（`ensureContrast(danger,
fillBase, 3.0)`，双主题对底 ≥3:1）边框三峰脉冲（Animator 驱动 150ms×3 ≈ 450ms 后自动复位）。
用于上位系统驳回条码（如批次不存在、状态不允许）时给操作员即时反馈——不影响已输入文本、
不触发监听器；脉冲进行中可用既有 `isPulseActive()` 观测。

```java
import org.swelement.ui.AstScanField;

AstScanField station = new AstScanField("扫描批次条码");
station.signalError();                 // 上位驳回：三峰脉冲反馈（≈450ms 自动复位）
boolean pulsing = station.isPulseActive();
```

### addActionListener 不支持（UOE）——扫码走 addScanListener

AstScanField 覆写 `addActionListener` / `removeActionListener` 为**恒抛 UnsupportedOperationException**
（A1 裁定）：action 通道与扫码提交争用同一个 Enter——注册回车监听即由内层文本域接管 Enter，
扫码提交绑定被截停，`addScanListener`、去重窗口、提交后清空与重聚焦全部失效，是隐蔽的坑。
经 `getFocusTarget()` 给内层文本域直挂 ActionListener 同样会接管 Enter，亦勿如此。
扫码提交一律用 `addScanListener`（A5 弱引用多播；旧单槽 `setScanListener` 已弃用仍可用）；需要「回车提交」语义的普通输入用 [Input](input.md) 的 `addActionListener`。

## ScanField 方法

| 方法 | 说明 |
|---|---|
| `AstScanField(String placeholder)` | 构造：占位提示；构造即装 ENTER 提交绑定（包装层 WHEN_ANCESTOR 常驻） |
| `addScanListener(Consumer<String>)` / `removeScanListener(Consumer<String>)` | 注册 / 注销非空提交监听（A5 弱引用多播，注册序触发；EDT；收 trim 后码；仅非空且非去重的提交回调——去重窗口/自动重聚焦语义不动；add(null) 抛 IAE、remove(null) 无操作；弱引用——匿名 lambda 请保持外部引用） |
| `setScanListener(Consumer<String>)` | **已弃用**（A5 单槽遗留口，二次注册覆盖；本口传 null 仅清除回调，语义保留）——改用 addScanListener / removeScanListener |
| `setDuplicateWindowMs(long)` | 同码去重窗口（ms）：默认 500；0 = 关闭；负值抛 IllegalArgumentException（消息附值） |
| `setAutoRefocus(boolean)` | 提交/接受后清空并重聚焦内层文本域（默认 true） |
| `isPulseActive()` | 空码脉冲是否进行中（动画完成回调自动复位） |
| `signalError()` | 异常信号脉冲（W12-T1）：公开触发与空码同款 danger 派生墨三峰脉冲（≈450ms 后自动复位）——上位系统驳回条码时的视觉反馈；不影响已输入文本 |
| `clear()` | 清空输入文本（提交路径与业务共用） |
| `getFocusTarget()` | 焦点目标（A1）：内层文本域（JComponent）；autoRefocus 待扫（addNotify）与提交后重聚焦均经此 |
| `refocus()` | 把焦点拉回扫码框（A1）：`getFocusTarget().requestFocusInWindow()`；窗口不可见时无操作 |
| `addActionListener` / `removeActionListener` | **不支持**（A1 裁定）：恒抛 UnsupportedOperationException——扫码提交走 `addScanListener` |
| `requestFocusInWindow()` / `requestFocus()` / `requestFocus(boolean)` / `isFocusOwner()` / `hasFocus()` | 焦点五件套（继承 AstInput，A1）转发内层文本组件：`requestFocus()` 为 void，其余返回 boolean；外层非 Tab 停靠点；点击装饰区即进入输入 |

## V1 边界

- **位移式 shake** 不做（需容器协作）——V2；
- **蜂鸣/声光反馈** 不做——V2；
- **前置条件联动**（如工位登录后才接受扫码）不做——V2；
- **多码缓冲队列** 不做（每枪即时提交/去重）——V2；
- **扫码枪前缀/后缀配置解析** 不做——V2+。

自检：`java -ea -cp out org.swelement.ui.AstScanField`
