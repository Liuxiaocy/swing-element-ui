# AstUpload 附件上传面板设计（V2 备忘池·阶段三降 V2 正式项）

日期：2026-09-27
状态：生效中
来源：阶段三收尾设计降 V2 备忘（CHANGELOG「Upload 与核心表单/表格场景耦合弱、独立文件管理语义自成体系，降 V2 单独立项」）；MES 场景：工单附件/SOP 文档/检验报告上传。
前置范式：B3 新组件（AstWizard/AstDynamicForm）的注册与自检先例；`AstProgress`（0-100 值域语义参照）；`AstIcon.Type`（87 个）。

## 1. 目标与定位

**附件上传列表面板**：选文件/拖入 → 队列（名称+大小+进度+状态）→ 传输进度与终态 → 移除/重试。
组件只负责**队列 UI 与状态机**；真实传输由业务实现 `UploadHandler` 执行（本库零网络依赖——
与全库一致；`cb.progress/success/failure` 回报）。

### V1 边界（明确不做）

- **分片/断点续传**（传输语义属业务层；状态机不阻碍未来扩展）。
- **缩略预览/文件类型图标**（`AstIcon` 无通用文件图标，不强造——状态图标方案见 §4）。
- **并发调度**：条目登记即触发 `handler.upload`，并发度由 handler 自理（组件不排队节流）。
- **目录递归拖入**：仅文件级（`DataFlavor.javaFileListFlavor` 默认行为）。

## 2. 数据与 API

```java
public class AstUpload extends AstDisplayComponent {
    /** 传输执行者：组件在条目登记/重试时调用 upload；实现须在完成后回报 cb。
     *  回调可能来自任意线程——组件内部 invokeLater 收敛（EDT 纪律）。 */
    public interface UploadHandler { void upload(Item item, Callback cb); }
    /** 回报通道：progress(0-100) / success / failure(reason)。终态封印：Item 达
     *  SUCCESS/FAILED/CANCELED 后任何迟到的 progress/success/failure 一律忽略。 */
    public interface Callback { void progress(int pct); void success(); void failure(String reason); }

    /** 单条队列项（组件内状态机，业务只读）：name/size(字节)/status/pct/reason。 */
    public static final class Item { public enum Status { WAITING, UPLOADING, SUCCESS, FAILED, CANCELED } }
    /** 状态变更通知（EDT）。 */
    public interface Listener { void onChanged(Item item); }

    public void setUploadHandler(UploadHandler h)             // null 清除（IAE 无——允许置空暂停）
    public void addFiles(java.io.File... files)               // 全部 null/不存在 → IAE 附值；
                                                              // 合法子集追加（即加即触发）
    public void setLimit(int max)                             // 超限追加被拒并 IAE？→ 不：返回被拒
                                                              // 数（setLimit 负值 IAE）
    public int getLimit()                                     // 0 = 无限制（默认）
    public void setAcceptFilter(java.io.FileFilter f)         // 文件选择器过滤（拖入不过滤？——
                                                              // 拖入同样应用，被滤除的忽略）
    public void cancel(Item it) / retry(Item it) / remove(Item it)   // 非法状态转换静默忽略：
                                                              // retry 仅 FAILED；remove 仅非 UPLOADING
    public void clearFinished()                               // 清终态条目
    public void addListener(Listener l) / removeListener(Listener l)
    public java.util.List<Item> getItems()                    // 不可变快照
}
```

- 状态机：`WAITING →（dispatch）→ UPLOADING →（cb）→ SUCCESS | FAILED`；
  `UPLOADING --cancel--> CANCELED`；`FAILED --retry--> WAITING（再 dispatch）`。
- 失败 reason 显示在行内 tooltip（状态图标 tooltip=「失败：reason」）。

## 3. 入口交互

- **点击选择**：面板头部「选择文件」按钮（AstButton 复用）→ `JFileChooser`
  （`setMultiSelectionEnabled(true)` 默认开；`setFileSelectionMode(FILES_ONLY)`；
  acceptFilter 应用）。
- **拖入**：`TransferHandler` 支持 `javaFileListFlavor`——dragOver 时边框高亮
  （primary 1px→2px + 浅 primary 底，Animator 过渡 150ms），drop 追加队列。
- 头部右侧：聚合进度（「2/5 已完成」caption 文本）+「清除已完成」（有终态条目时可用）。

## 4. 渲染（自绘，规范 §4 全套）

- 队列行高 = `getControlHeight(SizeTier)` 对应档（默认档 32）；行结构（自左向右）：
  文件名（ellipsis + tooltip 全名，宽随空间伸缩）→ 大小（caption 灰，B/KB/MB/GB
  1024 标准 1 位小数）→ 状态区（24px）→ 操作区（24px，仅 hover 显示 ×）。
- 状态区：UPLOADING = 行内 4px 进度细条（theme primary，自绘——AstProgress 组件不嵌入，
  值域语义对齐其 0-100）+ 百分比 caption；SUCCESS = `CIRCLE_CHECK`（success 墨）；
  FAILED = `CIRCLE_CLOSE`（danger 墨，tooltip=失败原因）；CANCELED = 灰 caption 文本「已取消」；
  WAITING = 灰 caption「等待」。
- 操作区：FAILED 行 = 「重试」caption 链接（primary 深色墨，AA）；非 UPLOADING 行 hover
  = `CLOSE` 图标按钮（TEXT_PLACEHOLDER→hover TEXT_REGULAR）。
- 空队列：`AstEmpty` 复用或同款提示行（「拖拽文件到此处，或点击选择」——文案中文直写，
  B3 Ruling-1 先例）。
- 对比度：全部文字/图标墨色走主题派生墨（primaryInk/dangerInk 同款公式），selfCheck
  双主题 `assertContrast` AA 全状态断言（含 hover/禁用）。

## 5. 线程与生命周期

- 所有业务回调经 `SwingUtilities.invokeLater` 收敛到 EDT 后再改状态机/repaint。
- removeOnUploading 静默忽略（上传中不可移除——终态/等待态才可）。
- 组件移除（removeNotify）不中断进行中上传（业务自行决定 cancel——文档注明）。

## 6. 注册与门禁（B3 先例）

- `build.bat`：SOURCES 追加 + 自检块（`--- AstUpload self-check（V2）---` 风格）。
- `run-checks.bat`：插入对应检查项并**全文重编号 [N/140]→[N/141]**（B3 python 字节安全
  重编号先例；TOTAL 汇总行同改）。
- 预期门禁：140 → **141** 项。

## 7. 自检方案（TDD）

1. **状态机**：WAITING→UPLOADING→SUCCESS 全链（handler 即答式）；失败链 + reason；
   终态封印（SUCCESS 后迟到 progress/failure 不改状态、不 repaint 计数变化）；cancel
   只在 UPLOADING 有效；retry 仅 FAILED 后重走全链；remove 状态非法静默。
2. **EDT 收敛**：后台线程回调 → 状态最终一致（有界轮询等待，B3 收尾防挂惯例）。
3. **队列管理**：addFiles null/不存在 IAE 附值；合法子集追加；limit 拒绝 + 返回被拒数；
   clearFinished 只清终态。
4. **渲染像素**：行结构墨迹（名称/大小/状态图标/×）；UPLOADING 进度条随 pct 伸长
   （像素探针）；ellipsis+tooltip（窄面板构造）；空态提示出现。
5. **交互命中**：选择按钮/重试链接/×按钮命中矩形 = 绘制矩形（命中即绘制硬规则）；
   hover 显隐 ×。
6. **拖放**：TransferHandler 直喂 `javaFileListFlavor` Transferable → 入队（headless
   可测路径——直接调 importData；dragOver 高亮像素断言可选项）。
7. **对比度**：双主题全状态 assertContrast。
8. 每任务收尾 `build.bat` → 0；T4 收尾 `run-checks.bat` → FAILED=0（**141** 项）。

## 8. 文档

- 新建 `docs/components/upload.md`（组件页：API 片段可编译 + MES 场景示例 + V1 边界）。
- README 索引、`docs/components.md`（若含组件清单）追加；`CHANGELOG.md` 一条（V2 备忘池
  销账口径）。
