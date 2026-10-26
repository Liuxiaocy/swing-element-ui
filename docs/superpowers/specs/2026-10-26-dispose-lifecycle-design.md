# A1 组件生命周期契约 设计文档（W2-0/1/2）

日期：2026-10-26 · 批次：W2 数据链路第一项（架构级，spec 先行）· 状态：已实现
规范依据：[component-design-guidelines.md](../component-design-guidelines.md)；清偿台账「已知限制」
（progress.md 2026-10-05 两轮审查批备注：AstAbstractComponent dispose 生命周期 / AstCrudPage 在途装载取消）。

## 1. 现状与病灶

| 病灶 | 根因 | 后果 |
|---|---|---|
| 离屏构造件泄漏 | 基类**构造期**向 ThemeManager/AstMessages 注册强引用监听；从未入显示层级的组件永远等不到 removeNotify | 长时运行工业上位机缓慢泄漏（台账原话：ThemeManager 强引用钉住离屏构造件） |
| 无显式销毁 | 基类只有 removeNotify（入树/出树钩），javadoc 提及 dispose 但无实现 | 自持 Timer/弹层注册/worker 无法随"业务弃用"收口 |
| CrudPage 在途装载 | `AsyncTasks.run` 返回的 SwingWorker 被丢弃；已有世代号（loadSeq）防**串台**但不可取消、页面销毁后回调仍会落死页 | 线程浪费 + 死页回填 |

## 2. 设计

### 2.1 弱引用广播注册表（防呆兜底层）

新增 `org.swelement.core.WeakListenerList<T>`（内部工具，无独立门禁条目——经两个消费方自检覆盖）：

- 底层 `List<WeakReference<T>>`，**synchronized** 全操作（旧裸 ArrayList 存在构造线程/EDT 竞态，顺带收敛）；
- `add`：purge 已死引用 → identity 去重（活引用中已含同实例则跳过）→ 追加弱引用；
- `remove` / `clear` / `snapshot()`（遍历顺带 purge）/ `liveCount()`；
- 语义不变量：**活组件可从窗口树/业务字段强达 → 弱引用存活 → 广播照常**；仅"除注册表外无任何强引用"的死组件被 GC 后自动出表。

ThemeManager.listeners 与 AstMessages.localeListeners 换用该容器；广播改为遍历 `snapshot()`，
单监听器异常留痕不阻断（语义逐字保留）。

### 2.2 dispose() 契约（确定性第一层）

`AstAbstractComponent`：

```java
public final void dispose()      // 幂等：注销两处全局广播 + anim.stopAll() + 置终态 + onDispose()
protected void onDispose()       // 子类钩：停自持 Timer、关弹层、取消在途 worker；须调 super
public final boolean isDisposed()
```

- **终态语义**：dispose 后 addNotify 不再重挂全局广播（防"死而复生"半僵态）；Swing 本地操作
  （add/repaint 等）不抛异常——dispose 是资源收口不是对象失效，use-after-dispose 不引入 ISE
  （Swing 生态惯例，V1 决策）。
- 与 removeNotify 分工：removeNotify = 出树瞬态停摆（可复活的动画/监听）；dispose = 业务终局。
- 双轨哲学（与 D6 同源）：**weak 注册表防呆兜底 + 显式 remove/dispose 确定性第一道**。

### 2.3 CrudPage 在途取消

- `loadAsync` 保存 `AsyncTasks.run` 返回的 SwingWorker 句柄；新装载发起先 `cancel(false)`
  （不打断已在跑的业务查询线程，只作废回调路径——与世代号双保险）；
- 成功/失败回调首行加 `isDisposed()` 守卫（页面 dispose 后不落死页）；
- `onDispose`：`loadSeq++` 作废在途 + `cancel(false)` + 清句柄。
- **removeNotify 不取消**（决策修订）：瞬态出树可能是暂时的（JTabbedPane 切页/动态表单重挂
  先例——基类 addNotify 重挂修复正是为这类场景），此时取消会丢"切页回来数据已刷新"的行为；
  瞬态串台由既有世代号守卫，终局取消归 dispose。

## 3. 自检方案

- **ThemeManager**：既有全量用例保留（适配 snapshot API）+ 弱引用泄漏探针（离屏匿名监听器 +
  GC 循环 ≤50×(gc+10ms) → liveCount 回落基线）。
- **AstMessages**：既有探针（identity 去重/坏监听器隔离/摘除）保留 + 同款弱引用泄漏探针。
- **AstAbstractComponent**：dispose 幂等（二次调用钩子仅一次）、isDisposed、onDispose 钩子触发、
  dispose 后 removeNotify/addNotify 组合安全。
- **AstCrudPage**：慢 loader（250ms）装载→立即 dispose → 等待超时后表数据不变（新守卫）；
  快速连续翻页旧回填不落（世代号既有行为回归）。

## 4. 决策记录

| # | 决策 | 被弃备选（原因） |
|---|---|---|
| 1 | 注册表弱引用（防呆）+ 显式注销（确定性）双轨 | 仅弱引用（时序不确定）；仅显式注销（忘调即泄漏，现状病灶） |
| 2 | dispose 不抛 use-after-dispose 异常 | 每方法 ISE（侵入全部 111 组件子类，Swing 生态无此惯例） |
| 3 | cancel(false) 不打断业务查询线程 | cancel(true) 中断（业务 load 可能持有 JDBC/IO 中间态，中断语义属业务层） |
| 4 | WeakListenerList 落 core、无独立门禁 | framework/util（AstMessages 在 framework.util，core 不依赖 framework，方向反了） |
| 5 | dispose 为 final 模板 + onDispose 钩 | 直接可覆写 dispose（子类漏 super 即破坏注销不变量） |
