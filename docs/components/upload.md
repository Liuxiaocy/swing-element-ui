# Upload 附件上传面板

V2 备忘池销账新增：附件上传列表面板——选文件/拖入 → 队列（名称+大小+进度+状态）→
传输进度与终态 → 移除/重试。组件只负责**队列 UI 与状态机**；真实传输由业务实现
`UploadHandler` 执行（**库零网络依赖**——与全库一致）。MES 场景：工单附件/SOP 文档/
检验报告上传。

```java
import org.swelement.ui.AstUpload;
import java.io.File;
import java.io.FileFilter;

AstUpload upload = new AstUpload();
// 真实传输由业务执行；cb 回报可来自任意线程——组件内部收敛到 EDT
upload.setUploadHandler(new AstUpload.UploadHandler() {
    public void upload(AstUpload.Item item, AstUpload.Callback cb) {
        cb.progress(40);                       // 进度 0-100
        cb.success();                          // 或 cb.failure("原因")
    }
});
upload.setLimit(10);                           // 队列上限，0 = 无限制（默认）
upload.setAcceptFilter(new FileFilter() {
    public boolean accept(File f) { return f.getName().endsWith(".pdf"); }
});
int rejected = upload.addFiles(new File("工单附件.pdf"));   // 返回超限被拒数
upload.addListener(new AstUpload.Listener() {
    public void onChanged(AstUpload.Item item) { /* 状态变化（EDT） */ }
});
upload.clearFinished();   // 清除已完成（终态）条目
```

## 状态机

`WAITING →（dispatch）→ UPLOADING →（cb）→ SUCCESS | FAILED`；
`UPLOADING --cancel--> CANCELED`；`FAILED --retry--> WAITING（再 dispatch）`。

- **登记即触发**：`addFiles`（及 `retry`）对 WAITING 条目立即调用
  `handler.upload(item, cb)`，并发度由 handler 自理（组件不排队节流）；
- **终态封印**：条目达 SUCCESS/FAILED/CANCELED 后，任何迟到的 progress/success/
  failure 一律忽略（已移除条目的迟到回调同样忽略）；
- **转换规则**：`cancel` 仅 UPLOADING 有效；`retry` 仅 FAILED 有效；`remove` 仅
  非 UPLOADING 可移除（上传中不可移除）——非法状态转换全部静默忽略；
- **暂停/恢复**：`setUploadHandler(null)` 置空后登记挂起 WAITING（暂停语义）；
  置回非 null 时全部 WAITING 立即 dispatch（恢复）；
- **失败原因**：`cb.failure(reason)` 的 reason 显示在行内状态图标 tooltip
  （「失败：reason」）。

## 入口交互

| 交互 | 行为 |
| --- | --- |
| 「选择文件」按钮 | `JFileChooser` 多选（FILES_ONLY），acceptFilter 应用 |
| 拖入文件 | `javaFileListFlavor` drop 追加；dragOver 边框高亮（primary 1px→2px + 浅 primary 底，150ms 过渡） |
| 「清除已完成」按钮 | 清终态条目（有终态条目时可用） |
| 失败行「重试」 | 转回 WAITING 并立即再 dispatch |
| 行尾 ×（hover 显示） | 移除该条目（非 UPLOADING 行） |
| 文件名 tooltip | 全名（窄面板 ellipsis 截断时） |
| 头部聚合文本 | 「n/m 已完成」caption |

`setAcceptFilter` 对选择/拖入/编程式追加统一生效，被滤除的忽略（不计入
`addFiles` 返回的被拒数——返回值只统计超限拒绝）。

## 队列摘要 API

表单级反馈与提交方对账用的三个只读口径（EDT 上调用，拉取即得、恒即时正确）：

| 方法 | 说明 |
|------|------|
| `getFileCount()` | 队列条目数：WAITING/UPLOADING/SUCCESS/FAILED/CANCELED **全部计入**；`setFormValue` 写入的待补文件名不计入 |
| `getFailedCount()` | 状态恰为 FAILED 的条目数（摘要行「M 个失败」/失败对账口径） |
| `getFileNames()` | 按入队序的文件名列表（不可变快照，下游修改抛 UnsupportedOperationException）；待补文件名按记录序返回 |

**分号边界（已申报）**：`getFormValue()` 的分号连接串在**文件名本身含分号**
时无法无损切分（"a;b.pdf;c.csv" 既可能是两个含分号名、也可能是三个名）——
需要逐名的消费方（表单摘要行 / 提交方对账）应改用 `getFileNames()`（与
getFormValue 同源口径，列表无损承载），分号串切分膨胀的边界就此闭合。

`getFormValue` / `setFormValue`（FormValueProvider 表单取值契约，EDT 上调用）：

- `getFormValue()` = 已入队文件名按入队序分号连接（"a.pdf;b.csv"；空队列为
  空串）；`setFormValue` 写入过待补文件名且此后无真实入队时，返回待补名
  分号串（回显口径）；
- `setFormValue(v)` 为**值级复位**：清空队列（含 UPLOADING 条目——不中断
  业务侧传输，迟到回报按已移除条目忽略）并把分号串记录为**待补文件名**——
  仅用于表单值回显与必填校验，**不重建队列条目**（`addFiles` 要求文件真实
  存在，表单回填的文件名本地往往无对应文件；真实文件仍须经 `addFiles`
  入队，入队后待补名被真实条目取代）。null / 空段（";;"）按无名字处理；
  不触发 Listener（与 remove/clearFinished 口径一致）。

## 线程纪律

- handler 回调（`cb.progress/success/failure`）可来自任意线程——组件内部经
  `SwingUtilities.invokeLater` 收敛到 EDT 后才改状态机/repaint；
- 所有公开方法须在 EDT 上调用（库内组件一致口径）；
- `removeNotify`（移出显示层级）**不中断**进行中的上传——是否 cancel 由业务自行决定
  （组件无从感知传输生命周期）。

## V1 边界（明确不做）

- 分片/断点续传（传输语义属业务层；状态机不阻碍未来扩展）；
- 缩略预览/文件类型图标（AstIcon 无通用文件图标，不强造）；
- 并发调度（登记即触发，不排队节流）；
- 目录递归拖入（仅文件级，`javaFileListFlavor` 默认行为）。

## 自检与门禁

`java -ea -cp out org.swelement.ui.AstUpload`（build.bat / run-checks.bat 挂项，
门禁现行 154）：状态机全链（即答式与后台线程回调收敛）、终态封印（迟到回报不改
状态/不通知）、cancel/retry/remove 转换规则（非法静默）、IAE 守卫（全非法入参附值、
setLimit 负值）、limit 拒绝与被拒数、acceptFilter 统一过滤、clearFinished 只清终态、
getItems 不可变快照、FormValueProvider 表单取值契约（入队名分号串 + setFormValue
待补名边界与真实入队取代）、队列摘要 API（getFileCount/getFailedCount/getFileNames
口径、不可变快照、终态与待补名计数）；像素域（行结构墨迹、进度细条随 pct 伸长、
ellipsis+tooltip、空态提示）、命中即绘制（重试链接/× 命中方 == 绘制方，hover 显隐）、
TransferHandler 直喂 `javaFileListFlavor` 入队与拖入高亮探针、双主题全状态对比度
（文字 AA 4.5、图形 3.0）。
