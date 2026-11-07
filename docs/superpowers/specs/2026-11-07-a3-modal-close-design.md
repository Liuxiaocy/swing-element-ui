# A3 弹层编程式关闭设计

- **日期**：2026-11-07
- **状态**：已批准（2026-11-07）
- **修订**：2026-11-07 写实施计划时补充 `isUserCloseEnabled` 只读方法（§4.1、§4.2、§5.5、§5.6、§8），用于 FormDrawer 失败恢复时保留开发者锁
- **来源**：《组件功能 API 完备性全局检查报告》（`docs/superpowers/2026-11-07-api-completeness-audit.md`）批次 A 的第一个子项目
- **分支**：`feat/a3-modal-close`
- **遵循**：`docs/superpowers/specs/component-design-guidelines.md`（§1 对比度、开关命名族裁定、组合层规范）

## 1. 目标

让 AstDialog、AstDrawer、AstFormDialog、AstFormDrawer 四个弹层都能用代码关闭；让 AstFormDialog / AstFormDrawer 支持真正的异步提交——开发者只需在保存成功时调用 `success()`、失败时调用 `fail()`，按钮转圈、保存期间锁住关闭、防重复提交都由组件负责；同时去掉组合层两处穿透基础件的反射。

## 2. 现状与问题

| 问题 | 位置 | 影响 |
|---|---|---|
| 四个弹层都没有公开的关闭方法 | AstDialog / AstDrawer 只有 `static void show(...)`；关闭通道 `DialogCardPanel.finish`、`DrawerPanel.close` 均为包私有 | 异步保存完成后无法关闭弹窗 |
| SubmitListener javadoc 要求异步场景「先返回 false，完成后自行关闭弹窗」 | `AstFormDialog.SubmitListener` | 文档描述的用法走不通 |
| 返回 false 后确定按钮立即恢复可点 | `setAsync` 路径 | 保存期间可重复提交 |
| `setAsync(true)` 的转圈转不起来 | 同步监听在 EDT 上执行，执行期间界面无法重绘 | loading 形同虚设 |
| 组合层反射穿透基础件 | `AstFormDialog.hookCardConfirm` 反射 `DialogCardPanel.okAction`；`AstFormDrawer.closeDrawerCard` 反射 `DrawerPanel.close` | JPMS 下首次使用即抛 IllegalStateException |

**既有约束（本设计不改变）**：
- 同一窗口同时只有一张对话框卡片、一张抽屉卡片；二次 show 同步取消前一张（`docs/deep-dive/modal-stack.md` 不变式「二次 show 同步清算前卡」）。因此「按窗口关闭」没有歧义。
- AstMessageBox 基于 `AstDialog.show`，在弹窗内再弹消息框会取消原弹窗。关闭前拦截（before-close）最常见的用法是弹「确定放弃修改？」，依赖「弹窗叠弹窗」能力，故本设计不做。

## 3. 范围

**做**：
- AstDialog：`close` / `isShowing` / `setUserCloseEnabled` / `ConfirmHandler` + `Completion` + 带确认通道的 `show` 重载
- AstDrawer：`close` / `isShowing` / `setUserCloseEnabled`
- AstFormDialog / AstFormDrawer：`AsyncSubmitListener` + `show` 重载 / `close` / `isShowing` / `setOnCancel`；`setAsync` 标记弃用；去掉反射
- `tools/CompositeBoundaryCheck` 新增「组合层禁止 `setAccessible`」规则
- 文档、演示页、CHANGELOG 同步

**不做**：
- 关闭前拦截（before-close）、弹窗叠弹窗、句柄式 API
- AstDrawer 的确认通道（抽屉没有确定按钮）
- 静态快捷 `AstFormDialog.show(owner, title, specs, listener)` 的异步版本
- AstFormDialog / AstFormDrawer 的其他 P1/P2 项（getValues、validate、setFieldEnabled/Visible、addField、reset 等）
- 版本号（批次 A 发布时统一升至 1.12.0）

## 4. API 设计

### 4.1 AstDialog（全部新增）

```java
/** 关闭 owner 上当前对话框，按取消处理：ResultCallback 收到 RESULT_CANCEL，淡出。 */
public static void close(Window owner)

/** 以指定结果码关闭；resultCode 只能是 RESULT_OK 或 RESULT_CANCEL。 */
public static void close(Window owner, int resultCode)

/** owner 上是否有对话框正在显示（已开始关闭的不算）。须在 EDT 调用。 */
public static boolean isShowing(Window owner)

/** 允许/禁止用户关闭当前对话框（取消按钮、×、Esc、点遮罩）；代码 close 不受影响。只作用于当前卡片。 */
public static void setUserCloseEnabled(Window owner, boolean enabled)

/** 开发者是否允许用户关闭（setUserCloseEnabled 设置的值；处理中的临时锁不计入）。无对话框时返回 true。须在 EDT 调用。 */
public static boolean isUserCloseEnabled(Window owner)

/** 确认通道：用户点确定或按 Enter 时，由组件在 EDT 上调用。 */
public interface ConfirmHandler {
    void onConfirm(Completion done);
}

/** 一次确认的结算句柄：只有第一次调用生效；任意线程可调。 */
public interface Completion {
    void success();             // 关闭，ResultCallback 收到 RESULT_OK
    void fail();                // 不关闭，确定按钮恢复可点
    void fail(String message);  // 同 fail()，并以 AstMessage.error(owner, message) 提示；message 为 null 或空串时等同 fail()
}

/** 带确认通道的 show；onConfirm 为 null 时与现有六参 show 完全一致。 */
public static void show(Window owner, String title, String okText, String cancelText,
                        JComponent body, ResultCallback cb, ConfirmHandler onConfirm)
```

命名依据：`setUserCloseEnabled` 按规范「开关命名族裁定」——关掉后少一种交互（用户关闭），走 `setXxxEnabled`。

### 4.2 AstDrawer（全部新增）

```java
public static void close(Window owner)                                 // 滑出关闭，触发 onClosed
public static boolean isShowing(Window owner)                          // 须在 EDT 调用
public static void setUserCloseEnabled(Window owner, boolean enabled)  // ×、Esc、点遮罩
public static boolean isUserCloseEnabled(Window owner)                 // 无抽屉时返回 true；须在 EDT 调用
```

### 4.3 AstFormDialog / AstFormDrawer

```java
// 嵌在 AstFormDialog 中，AstFormDrawer 复用（与既有 SubmitListener 的复用方式一致）
public interface AsyncSubmitListener {
    /** 校验通过后在 EDT 上调用；耗时操作须自起线程（推荐 AsyncTasks.run），完成后调用 done.success() 或 done.fail()。 */
    void onSubmit(Map<String, String> values, AstDialog.Completion done);
}

// 两者各自新增
public void show(Window owner, AsyncSubmitListener listener)
public void close()                            // 只关本实例的卡片；按取消处理（触发 onCancel）；处理中也能关
public boolean isShowing()                     // 须在 EDT 调用
public AstFormDialog setOnCancel(Runnable r)   // AstFormDrawer 上返回 AstFormDrawer；传 null 表示清除

// 两者都标记弃用（行为不变）
@Deprecated public AstFormDialog setAsync(boolean async)
```

**重载区分**：两个 `show` 的监听器参数个数不同（SubmitListener 一个、AsyncSubmitListener 两个），lambda 按参数个数选择重载。`show(owner, null)` 会产生编译期歧义——null 本就被拒绝，无实际影响。`setAsync` 对 AsyncSubmitListener 无效（异步监听恒显示 loading）。

## 5. 行为

### 5.1 用户关闭锁

- 「用户关闭」指取消按钮、×、Esc、点遮罩四条路径。对话框的遮罩关闭仍受 `setDefaultDismissOnMaskClick` 控制；抽屉点遮罩恒可关闭。
- **两把锁独立记录**：开发者锁（`setUserCloseEnabled`）与处理中锁（确认通道自动加）。用户关闭可用 ⇔ 两把锁都未锁。处理结束只解处理中锁，不会解开开发者锁。
- 锁住时取消按钮与 × 显示为禁用；解锁后恢复。
- 代码调用 `close` 不受锁影响（开发者可强制关闭）。
- 锁随卡片存在：卡片关闭后失效，下次打开默认允许关闭。

### 5.2 确认通道与处理中状态

1. 点确定或按 Enter：若未传 ConfirmHandler，保持现状（`finish(RESULT_OK)`）。
2. 传了 ConfirmHandler：在 EDT 上调用 `onConfirm(done)`。
3. `onConfirm` 返回时 done 已结算 → **不进入处理中**。同步校验、分步模式的「下一步」因此不会闪一下转圈。
4. 返回时 done 未结算 → 进入处理中：确定按钮 `setLoading(true)`，处理中锁上锁，忽略后续的确定点击与 Enter。`onConfirm` 在 EDT 上执行，其间用户无法操作，返回后再加锁不会漏掉任何输入。
5. `success()` → 结束处理中 → `finish(RESULT_OK)`；`fail()` → 结束处理中，确定按钮恢复，解开处理中锁。
6. `onConfirm` 同步抛出 RuntimeException → 按 `fail()` 处理，在 System.err 打一行日志（附类名与消息、不打堆栈，沿用 A6 约定）。

### 5.3 Completion 结算规则

- 只有第一次 `success` / `fail` 生效，之后的调用被忽略。
- 卡片已关闭（代码强制关闭、二次 show 顶替、宿主窗口被关）后才到达的结算静默忽略，不抛异常。
- 可在任意线程调用，内部切换到 EDT 执行。

### 5.4 无取消按钮的对话框按 Esc

- 现状：`triggerCancel` 在没有取消按钮时退化为 `triggerConfirm`（Esc 等于点确定）。
- 带 ConfirmHandler 时：Esc 改为与点 × 一致（按取消关闭），不触发确认通道，避免按 Esc 意外提交。
- 不带 ConfirmHandler 时保持现状（AstMessageBox.alert 等行为不变）。

### 5.5 组合层

- **AstFormDialog**：改用 4.1 的带确认通道的 `show`，在 ConfirmHandler 内依次处理分步推进、全量校验、调用监听器：
  - 同步 SubmitListener：返回 true → `success()`；返回 false 或抛异常 → `fail()`。既有契约不变；`setAsync(true)` 时保留旧的按钮 loading 外观。
  - AsyncSubmitListener：把 done 交给开发者；确定按钮 loading 文案取既有键 `formdialog.saving`。
- **AstFormDrawer**：自建处理中状态——提交按钮 loading（`formdialog.saving`）、自身取消按钮禁用、`AstDrawer.setUserCloseEnabled(owner, false)`；`success()` → `AstDrawer.close(owner)`；`fail()` → 恢复，抽屉的用户关闭只恢复到进入处理中之前的状态（进入前用 `AstDrawer.isUserCloseEnabled` 记录，保留开发者锁，满足 5.1「两把锁独立」）。FormDrawer 自带的取消按钮同样受开发者锁约束。Completion 由 FormDrawer 自行实现，遵循 5.3 的规则。
- **onCancel 触发时机**：只要没有提交成功就关闭——取消按钮、Esc、×、点遮罩、`close()`、被同一窗口的新弹窗顶替。提交成功不触发。
- **close() / isShowing() 只针对本实例最近一次 show 的卡片**：卡片已被顶替时，`close()` 无操作、`isShowing()` 返回 false，不会误关其他弹窗。
- **去反射**：删除 `hookCardConfirm`、`closeDrawerCard`；改写两个类注释中的「承载实现说明」。
- SubmitListener 的 javadoc 改为指向 AsyncSubmitListener。

### 5.6 参数校验与线程

| 方法 | owner 为 null | owner 非 RootPaneContainer | 调用线程 |
|---|---|---|---|
| `close(owner)` | IllegalArgumentException | 无操作 | 任意（自动切换到 EDT） |
| `close(owner, resultCode)` | 同上；resultCode 非法也抛 IAE | 无操作 | 任意 |
| `isShowing(owner)` | IllegalArgumentException | 返回 false | EDT |
| `setUserCloseEnabled(owner, b)` | IllegalArgumentException | 无操作 | 任意 |
| `isUserCloseEnabled(owner)` | IllegalArgumentException | 返回 true | EDT |
| `Completion` 的方法 | — | — | 任意 |
| `ConfirmHandler.onConfirm` / `AsyncSubmitListener.onSubmit` | — | — | 由组件在 EDT 上调用 |
| AstFormDialog / AstFormDrawer 的 `close()` | — | — | 任意（自动切换到 EDT） |
| AstFormDialog / AstFormDrawer 的 `isShowing()` | — | — | EDT |
| `setOnCancel` 注册的回调 | — | — | 由组件在 EDT 上调用 |

参数校验在调用线程同步完成；重复 `close`、没有卡片时 `close`（含实例从未 show 过）均为无操作。

## 6. 颜色方案与对比度

引用规范 §1.1：**任何状态下，文字颜色与背景色的对比度必须满足 WCAG 2.1 AA（≥ 4.5:1）**。

本设计不引入新颜色，只引入「锁定 / 处理中」这一新的状态组合：

| 元素 | 状态 | 颜色来源 | 对比度保障 |
|---|---|---|---|
| 确定按钮 | 处理中（loading） | AstButton 既有 loading 态 | AstButton.selfCheck 已断言 |
| 取消按钮 | 锁定（禁用） | AstButton 既有禁用态（文字 `#606266`，底 `#F5F7FA` / 白） | AstButton.selfCheck 已断言；AstDialog 与 AstFormDrawer 的 selfCheck 在锁定态补断言 |
| × | 锁定（禁用） | AstCloseButton 既有禁用绘制（`theme().getTextPlaceholder()`） | 例外登记，见下 |

**例外登记（依规范 §1.5）**：× 是非文字图形，锁定时属于不可操作的控件；WCAG 2.1 SC 1.4.3 / 1.4.11 对不可操作的控件不设对比度要求。沿用库内既有的禁用 × 画法（AstTag、AstAlert 的禁用态同款）。selfCheck 断言 × 在锁定时确实切换为禁用态（状态正确性），不做 AA 断言。

## 7. 动画

不新增动画：
- 处理中的转圈 = AstButton 既有 loading 动画（走 AnimationClock 共享时钟，受 `swelement.animation=false` 全局降级控制）。
- 关闭 = 既有淡出（对话框）/ 滑出（抽屉）。
- 锁定 / 解锁 = 按钮既有的启用态切换；× 立即切换颜色。

## 8. 自检方案（TDD：先写会失败的断言，再实现）

**AstDialog.selfCheck 新增**：
1. `close(owner)` → 回调 RESULT_CANCEL、`isShowing` 为 false；`close(owner, RESULT_OK)` → RESULT_OK；非法结果码与 null owner → IAE；非 RootPaneContainer owner → close 无操作、isShowing 为 false；无卡片时 close 无操作，重复 close 幂等。
2. `setUserCloseEnabled(false)`：取消按钮、×、Esc、点遮罩（用例中开启遮罩关闭）均关不掉；取消按钮与 × 处于禁用态；代码 close 仍可关闭；卡片关闭后再次 show 默认可关闭；`isUserCloseEnabled` 随之变化。
3. ConfirmHandler 同步 `success` → RESULT_OK 且未进入处理中；同步 `fail` → 不关闭且未进入处理中。
4. 异步：确认后进入处理中（确定按钮 loading、用户关闭被锁）；处理中再次确认不会重复调用 onConfirm；后台线程调用 `success` → 以 RESULT_OK 关闭；`fail` → 按钮恢复、解锁。
5. 只结算一次：`success` 后再 `fail` 无效；卡片关闭后到达的 `success` 静默忽略、不抛异常。
6. `onConfirm` 抛异常 → 按 fail 处理（stderr 一行、无堆栈）。
7. 无取消按钮且带 ConfirmHandler：Esc → RESULT_CANCEL，且不调用 onConfirm。
8. 两把锁独立：开发者锁住后处理中又失败，仍保持锁定。
9. `AstDialog.close(owner)` 能关闭 AstMessageBox。
10. 对比度：锁定态取消按钮禁用文字满足 AA；× 锁定时为禁用态。

**AstDrawer.selfCheck 新增**：`close` 关闭并触发 onClosed；`isShowing` 前后正确；`setUserCloseEnabled(false)` 下 ×、Esc、点遮罩关不掉，× 处于禁用态，代码 close 可关；null owner → IAE。

**AstFormDialog / AstFormDrawer.selfCheck 新增**：
1. 异步成功：onSubmit 收到全部字段值；处理中锁定生效；`success` 关闭且不触发 onCancel。
2. 异步失败：`fail("msg")` 不关闭、按钮恢复、解锁。
3. 分步模式点「下一步」不进入处理中。
4. onCancel：取消、Esc、`close()`、被新弹窗顶替各触发一次；提交成功不触发；`setOnCancel(null)` 清除。
5. `close()` 不误关：实例的卡片被其他弹窗顶替后，调用 `close()` 不影响新卡片。
6. 同步 SubmitListener 与 `setAsync` 的既有断言保持通过。
7. 对比度（AstFormDrawer）：处理中自身取消按钮的禁用文字满足 AA（FormDialog 的取消按钮属于 AstDialog 卡片，由 AstDialog 的断言覆盖）。
8. 开发者锁保持（AstFormDrawer）：先 `AstDrawer.setUserCloseEnabled(owner, false)` 再提交失败，抽屉仍保持锁定，自带取消按钮也关不掉。

**CompositeBoundaryCheck**：新增规则「composite 包源码禁止出现 `setAccessible(`」，违规时打印文件与行号、以非 0 退出。正向用例：在临时目录放置含 `setAccessible(` 的伪组合层源码，门禁应报红（退出码 1）；反向用例：去掉反射后的真实代码库应通过。

**全量门禁**：`run-checks.bat`（或 `python3 tools/run-checks.py`）全绿；DocSnippetCheck 通过。

## 9. 文档

| 文件 | 改动 |
|---|---|
| `docs/components/dialog.md` | close / isShowing / setUserCloseEnabled / ConfirmHandler 小节与示例 |
| `docs/components/drawer.md` | close / isShowing / setUserCloseEnabled 小节与示例 |
| `docs/components/formdialog.md` | AsyncSubmitListener 异步保存示例、setOnCancel、close / isShowing；setAsync 标注弃用 |
| `docs/components/formdrawer.md` | 同上 |
| `docs/components/messagebox.md` | 补一句：可用 `AstDialog.close(owner)` 关闭消息框 |
| `docs/framework/api-checklist.md` | setAsync 条目更新为 AsyncSubmitListener |
| `docs/deep-dive/modal-stack.md` | 重写 §7「异步提交与恢复」；§8 不变式清单新增：结算只生效一次、过期结算忽略、两把锁独立、组合层零反射 |
| `CHANGELOG.md` | `[未发布]` 新增 feat 条目 |
| 源码 javadoc | SubmitListener；AstFormDialog / AstFormDrawer 类注释 |

## 10. 演示页

改造 ComponentShowcase 中 FormDialog 现有的「异步提交」按钮：改用 AsyncSubmitListener，在后台线程模拟 2 秒保存（期间按钮转圈、无法关闭）；第一次提交调用 `done.fail("模拟网络错误")` 演示失败提示，再次提交成功关闭。

只修改既有键的文案，不新增键：`demo.formdialog.section`、`demo.formdialog.async-btn`、`demo.formdialog.async-hint`，以及 `demo.formdrawer.hint` 中提到 setAsync 的部分。四源同步（DEFAULTS + messages / messages_zh_CN / messages_en）。

## 11. 兼容性

- 全部为新增 API；`setAsync` 仅标记 `@Deprecated`，行为不变；SubmitListener 契约不变。下游代码无需修改。
- 包私有的内部结构（DialogCardPanel、DrawerPanel）会调整，不影响公开 API。
- 版本号本子项目不改，批次 A 发布时统一升至 1.12.0。

## 12. 验收标准

- 四个弹层都能用代码关闭；`isShowing` 可查询状态。
- FormDialog / FormDrawer 的异步提交无需开发者自己管理 loading、关闭锁和防重复提交。
- 组合层源码零 `setAccessible`，并由门禁守护。
- 第 8 节的全部自检断言、全量门禁与文档门禁通过。
