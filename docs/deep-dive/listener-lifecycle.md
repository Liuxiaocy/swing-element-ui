# 监听器生命周期：强引用组件表与弱引用进程级注册表

> 全库的「全局资源监听」有一个统一模式：WeakListenerList（104 行） +
> 三段式生命周期（构造注册 / removeNotify 摘 / addNotify 重挂 / dispose
> 终局）。ThemeManager 主题广播、AstMessages 语言广播两个进程级注册表
> 走它；组件级事件监听（B6 changeListeners 等）自 2026-12-07 起改走
> ListenerList（强引用）。本文剖析这套容器与生命周期设计。

> **现行规则（2026-12-07 修订）**：组件级事件用 `ListenerList`（强引用），只有 `ThemeManager`、`AstMessages` 两个进程级注册表用 `WeakListenerList`。本文 §1–§3 讲的监听器三种死法与容器设计仍然适用；2026-11-08 A5 的做法（组件级也走弱引用）已被决策日志 D27 取代，本文在 §4.1 末尾和 §4.2 的历史小节里保留作历史。

## 1. 问题：Swing 监听器的三种死法

| 死法 | 场景 | 后果 |
|---|---|---|
| **泄漏** | 强引用列表持有已废弃组件的监听器 | 组件永不回收 → 内存泄漏 |
| **僵尸回调** | 组件已死（字段置 null / 已 dispose）但监听器仍被触发 | NPE / 幽灵行为（B7 案例） |
| **重复触发** | 组件重挂时重复注册 | 一次事件回调 N 次 |

裸 `ArrayList<Listener>` 三种全占：强引用（死 1）、不判活（死 2）、
不查重（死 3）。

## 2. WeakListenerList 的四个决定

```java
public class WeakListenerList<T> {
    private final List<WeakReference<T>> list = new ArrayList<WeakReference<T>>();

    public synchronized void add(T l) {
        if (l == null) return;
        purge();                                   // ① add 时顺带清死引用
        for (WeakReference<T> r : list)
            if (r.get() == l) return;              // ② 身份查重（== 非 equals）
        list.add(new WeakReference<T>(l));
    }

    public synchronized List<T> snapshot() {
        // ③ 快照即清理：迭代中 get()==null 的弱引用就地 remove
    }
}
```

1. **弱引用**：监听器生命周期归调用方——组件废弃后 GC 自然回收，
   下次 snapshot/purge 清理。语义转变：库不「拥有」监听器，只「订阅」它
2. **身份查重（==）**：重挂路径的重复 add 幂等；用 equals 会把「值相等
   的不同监听器」误判为重复（lambda 每次新建实例的场景必错）
3. **全操作 synchronized**：ThemeManager 广播存在构造线程与 EDT 的注册
   竞态（旧裸 ArrayList 实证）——监听表是跨线程共享结构，不是纯 EDT 资产
4. **快照迭代**：广播前取防御拷贝，监听器回调中增删监听不污染本次迭代
   （ConcurrentModificationException 免疫）；顺带清死引用

## 3. 广播侧纪律：异常隔离 + 可定位日志

```java
// 摘录：ThemeManager.fireThemeChanged——快照迭代 + 异常隔离 + 可定位日志
private static void fireThemeChanged(Theme oldTheme, Theme newTheme) {
    List<ThemeChangeListener> snapshot = listeners.snapshot();
    for (ThemeChangeListener l : snapshot) {
        try { l.onThemeChanged(oldTheme, newTheme); }
        catch (RuntimeException e) {
            System.err.println("[ThemeManager] theme listener "
                + l.getClass().getName() + " threw: " + e);   // B7：附类名
        }
    }
}
```

单监听器异常不影响其他监听器（隔离），但**留痕必须可定位**——B7 之前
日志只有异常没有类名，半构造僵尸实例的 NPE 无法归因。

## 4. 三段式生命周期（消费侧契约）

WeakListenerList（进程级注册表）只是容器；正确的生命周期在基类
`AstAbstractComponent` 统一实现：

```
构造：ThemeManager.addThemeChangeListener(this) + AstMessages.addLocaleChangeListener(this)
      构造器校验失败：failConstruction(...)——先摘掉这两个监听，再把异常抛出去（2026-12-08）
addNotify：if (!disposed) 重挂（A1：dispose 终态不重挂——防死而复生半僵态）
removeNotify：摘全局监听 + anim.stopAll + 瞬态进度复位
dispose()：removeThemeChangeListener + onDispose() 钩子（终局收口）
```

三段式的意义：**每个阶段有独立的语义**——构造是「表达意愿」，出层是
「暂停」（可复活），dispose 是「终局」（不可逆）。B7 的半构造僵尸正是
违反了「构造」段的完整性（基类段成功注册、子类段 IAE 中断）；2026-12-08
起构造器里的校验失败经基类的 `failConstruction` 抛出，先摘监听再抛，
「构造」段不再留半成品（规范 §9.2；`AstAbstractComponentTest` 对全部后代类
的带参公共构造器做普查）。B1 复审的 dispose 门正是终局段的强化。
任何新增全局监听都应走同一三段式。

### 4.1 两类注册表的分工

组件级事件用 `ListenerList`（强引用）：匿名 lambda 直接传入，不会被垃圾回收吞掉。

```java
import java.util.function.Consumer;
import org.swelement.ui.AstSwitch;

Consumer<Boolean> on = v -> System.out.println("开关=" + v);
AstSwitch sw = new AstSwitch();
sw.addChangeListener(on);   // 组件级 ListenerList 强引用持有；匿名 lambda 直接传入亦可
```

进程级注册表（`ThemeManager` / `AstMessages`）仍用 `WeakListenerList`（弱引用）：调用方若需要回调
一定发生，要自己保持引用（演示页的 `LOCALE_REBUILD` 是例子）。同为进程级弱引用表的 `HoverRelay`（叶子悬停接力）是另一种做法：`track` 把回调挂在宿主的 client property 上持有（宿主须为 `JComponent`），调用方传匿名回调也安全，不必自己保持引用；代价是回调不会自行消失，覆盖注册时要先摘旧回调。

> 历史（2026-11-08 A5，已被决策日志 D27 取代）：当时组件级监听也走 WeakListenerList，要求调用方
> 保持强引用、否则 GC 后静默失效（本节旧称「消费方显影：弱引用的代价」）；AstFilterBar 曾为绕开
> 弱引用而设的 `textWiredListeners` 强持字段与演示页同类写法已随 D27 删除。

### 4.2 组件级注册规范（A5 统一，2026-11-08）

> 本节是 2026-11-08 A5 批次的历史记录：第 1 条已按 2026-12-07 决策日志 D27 更新为现行规则；第 3 条
> 「迁移到 add 时须长命引用持有」的弱引用迁移要求已被 D27 取消（add 通道现为强引用，见 §4.1）；
> 其余纪律（fire 分工、legacy 双轨、名实修复）仍然有效。

A5 批次把全库 20 个组件的 24 个单槽监听位（直赋字段 + 单 fire 点：二次注册互相顶掉、
不可注销、多模块订阅须自行聚合）统一为本容器的组件级用法，规范钦定于
`docs/superpowers/specs/component-design-guidelines.md`「监听器注册规范」节。三条纪律：

1. **组件级事件用 `ListenerList`（强引用、identity 去重、快照迭代）**；新增注册口 `add(null)` 抛 IAE，
   存量注册口保持各自的 null 口径（文档写「null 忽略」的继续忽略，见决策日志 D27）；
   `remove(null)`/`remove(未注册)` 幂等。判别力有钉：`ListenerListTest` 断言匿名监听器在 GC 之后
   仍然存活。
2. **简单循环与异常隔离的分工收口**：组件级多播 fire = `snapshot()` **简单循环、不逐个 try/catch**
   ——监听器是组件使用方自己的代码，抛错即沿触发调用栈冒泡、尽早暴露；**异常隔离 + 附类名日志**
   （§3）只属于**全局资源广播**（ThemeManager/AstMessages）：那里的监听方是全库任意组件
   （历史上含半构造僵尸；源头已堵，见 §4），一个坏监听器不得拖垮整个主题/语言切换。两种 fire 形态各守其域，
   组件级不为「看起来更稳」而加 catch 吞错。
3. **legacy 双轨过渡**：既有单槽 setter（`setValueListener`/`setChangeListener`/…）**原行为逐字保留**
   （含各自 null 语义：抛 IAE 的继续抛、清除的继续清）+ `@Deprecated`；legacy 单槽与多播表分离双轨，
   fire 恒 **legacy 槽先、多播按注册序后**——下游零改动，新代码一律 add/remove。注意 legacy 槽是
   **强引用**（匿名 lambda 直传安全），迁移到 add 时须同时把监听器提升为字段/长命引用持有，
   否则即落入 §4.1 的静默失效。双轨为过渡期形态，删 legacy 槽留下个大版本。

两处名实修复随规范落地：AstMentions `addMentionListener` 原为单槽直赋（名 add 实 set），修正为
真追加 + 补 `removeMentionListener`（null 由「清除」改抛 IAE，随规范收口）；AstSteps 的步骤点击
监听原「只存不派发」，补命中检测接线后真实触发。Mentions 是 24 槽中**唯一没有 legacy 强引用槽兜底**
的一件——旧名直接变成弱引用通道，A5 前匿名直传的调用方随之落入 §4.1 静默失效（库内演示页的提及回显
即实例：T5 改经 `putClientProperty` 挂事件源强持修复——生命周期 = 组件，GC 探针实证修复前丢失、
修复后存活；静态表强持不可取，showcase 每次进页重建面板，静态表会钉住旧面板树）。AstTable 三槽（行点击/行双击/粘贴）沿
`addCellEditListener` 先例走「门面多播聚合、内核单槽 = 聚合点」：旧门面 setter 改写门面 legacy 槽
而非直写内核，新旧共存不互相顶掉。桥的去留按内核语义分治：行点击/粘贴桥常驻（内核对这两槽只做
「非 null 即调」，空扇出不改任何分流）；**行双击桥随在册装卸**——内核双击分支以「双击槽非 null」为
入口、命中即 return，常驻桥会让 add→remove 清空后的表永远停在「注册态」、双击手势第二击被吞
（终审修复：remove 清空即卸桥，恢复未注册的落穿语义，与 AstTree 同口径）。

## 5. 事件回放与线程

- **快照迭代**期间监听器允许再操作组件（增删监听/触发新事件）——防御
  拷贝保证迭代稳定
- 广播线程跟随触发线程：ThemeManager.setCurrent 若在后台线程调用，
  onThemeUpdated 亦在后台执行（库级既有约定，AstTypewriter/AstMarkdown
  同构；如需统一收口应在 ThemeManager 广播层 EDT 化——已入债务池）

## 6. 不变式清单

| 不变式 | 锚 |
|---|---|
| ListenerList：强引用、add 幂等（identity ==）、快照即拷贝（组件级事件专用） | ListenerList.add / snapshot |
| WeakListenerList：弱引用、add 幂等（identity ==）、null 忽略、snapshot 即清理（死引用就地移除）——只用于进程级注册表（ThemeManager / AstMessages） | WeakListenerList.add / snapshot() 迭代体 |
| 广播异常隔离 + 日志附监听器类名 | fireThemeChanged（B7）——全局资源广播专属，组件级 fire 为简单循环不隔离（§4.2） |
| 构造注册 / 出层摘除 / 重挂恢复 / dispose 终局 | AstAbstractComponent 四点 |
| dispose 后 addNotify 不重挂 | 基类 `if (disposed) return`（A1） |
| 进程级弱引用 = 调用方保持强引用（组件级已改 ListenerList 强引用） | ThemeManager / AstMessages 的 add API javadoc |
| 组件级事件监听 add/remove 成对、add(null) IAE、remove 幂等（A5 20 组件 24 槽） | 各组件 A5 add/remove 对（§4.2） |
| fire 恒 legacy 槽先、多播按注册序后（A5 过渡期） | 各组件 fire 点 |

## 7. 小结

`ListenerList`（组件级强引用）与 WeakListenerList（进程级弱引用 + 身份
查重 + 全同步 + 快照迭代）把「监听器管理」从散落的手工代码收敛为有
明确语义的容器，三段式生命周期把「何时注册/何时摘除/何时终局」从
组件自由发挥收敛为基类统一契约。两个容器 + 基类四点 = 全库监听管理
的全部复杂度。
