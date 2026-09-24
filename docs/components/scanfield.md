# ScanField 扫码输入框

扫码枪（键盘仿真：快速字符流 + Enter 结尾）的车间级输入框（P2-E）：连续作业
**零额外点击**、同码误扫**去重**、空码**视觉反馈**——批次绑定、工位报工的核心交互。
继承 AstInput（包装容器 + 内嵌文本域），在其上叠加扫码语义；占位提示、前后缀、
清空按钮等输入框既有能力全部沿用（见 [Input](input.md)）。

```java
import org.swelement.ui.AstScanField;
import java.util.ArrayList;
import java.util.List;

AstScanField scan = new AstScanField("扫描批次条码");   // 构造即装 ENTER 提交绑定
final List<String> boundLots = new ArrayList<String>();
scan.setScanListener(code -> boundLots.add(code));      // 非空提交回调（EDT；收 trim 后码）——MES 绑定批次
scan.setDuplicateWindowMs(500);                         // 同码去重窗口：默认 500ms；0 = 关闭；负值抛 IAE（消息附值）
scan.setAutoRefocus(true);                              // 提交后清空并重聚焦内层文本域（默认 true）
```

## 提交机制

ENTER 提交绑定挂**包装层** `WHEN_ANCESTOR_OF_FOCUSED_COMPONENT`——焦点宿主是
内层文本域，按键沿祖先链解析到本绑定（内层 field 未注册 ActionListener、不装
notify-field-accept，无冲突）。扫码枪回车即触发：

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

## ScanField 方法

| 方法 | 说明 |
|---|---|
| `AstScanField(String placeholder)` | 构造：占位提示；构造即装 ENTER 提交绑定（包装层 WHEN_ANCESTOR 常驻） |
| `setScanListener(Consumer<String>)` | 非空提交回调（EDT；收 trim 后码）；传 null 仅清除回调，组件仍可用（照常清空 + 重聚焦） |
| `setDuplicateWindowMs(long)` | 同码去重窗口（ms）：默认 500；0 = 关闭；负值抛 IllegalArgumentException（消息附值） |
| `setAutoRefocus(boolean)` | 提交/接受后清空并重聚焦内层文本域（默认 true） |
| `isPulseActive()` | 空码脉冲是否进行中（动画完成回调自动复位） |
| `clear()` | 清空输入文本（提交路径与业务共用） |

## V1 边界

- **位移式 shake** 不做（需容器协作）——V2；
- **蜂鸣/声光反馈** 不做——V2；
- **前置条件联动**（如工位登录后才接受扫码）不做——V2；
- **多码缓冲队列** 不做（每枪即时提交/去重）——V2；
- **扫码枪前缀/后缀配置解析** 不做——V2+。

自检：`java -ea -cp out org.swelement.ui.AstScanField`
