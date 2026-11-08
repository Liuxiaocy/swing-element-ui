# WeakListenerList 与全局资源监听三段式

> 全库的「全局资源监听」有一个统一模式：WeakListenerList（104 行） +
> 三段式生命周期（构造注册 / removeNotify 摘 / addNotify 重挂 / dispose
> 终局）。ThemeManager 主题广播、AstMessages 语言广播、组件级监听
> （B6 changeListeners 等）全部走它。本文剖析为什么这个 104 行的类值得
> 一篇文档。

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
List<ThemeChangeListener> snapshot = listeners.snapshot();
for (ThemeChangeListener l : snapshot) {
    try { l.onThemeChanged(oldTheme, newTheme); }
    catch (RuntimeException e) {
        System.err.println("[ThemeManager] theme listener "
            + l.getClass().getName() + " threw: " + e);   // B7：附类名
    }
}
```

单监听器异常不影响其他监听器（隔离），但**留痕必须可定位**——B7 之前
日志只有异常没有类名，半构造僵尸实例的 NPE 无法归因。

## 4. 三段式生命周期（消费侧契约）

WeakListenerList 只是容器；正确的生命周期在基类
`AstAbstractComponent` 统一实现：

```
构造：ThemeManager.addThemeChangeListener(this) + AstMessages.addLocaleChangeListener(this)
addNotify：if (!disposed) 重挂（A1：dispose 终态不重挂——防死而复生半僵态）
removeNotify：摘全局监听 + anim.stopAll + 瞬态进度复位
dispose()：removeThemeChangeListener + onDispose() 钩子（终局收口）
```

三段式的意义：**每个阶段有独立的语义**——构造是「表达意愿」，出层是
「暂停」（可复活），dispose 是「终局」（不可逆）。B7 的半构造僵尸正是
违反了「构造」段的完整性（基类段成功注册、子类段 IAE 中断）；B1 复审
的 dispose 门正是终局段的强化。任何新增全局监听都应走同一三段式。

### 4.1 消费方显影：弱引用的代价

弱引用语义要求调用方**保持强引用**：

```java
Consumer<Boolean> on = v -> ...;   // 字段/局部长命变量持有
sw.addChangeListener(on);          // 若匿名 lambda 直接传入且无外部引用 → GC 后静默失效
```

A1 起 AstFloatField 的 `addChangeListener` 与 AstInput / AstFloatField 的 `addActionListener`（回车提交）
同走 WeakListenerList 同款弱引用多播，消费方纪律不变——库内实证：AstFilterBar 经两公开通道动态接线，
接线 lambda 存入 `textWiredListeners` 字段强持（GC 哨兵自检钉守护），匿名直传会在 GC 后静默失效。

这是有意为之的权衡：**失效方向安全**——弱引用的失效模式是「不再收到
回调」（可发现、无副作用），强引用的失效模式是「泄漏 + 僵尸回调」（不可
见、有副作用）。javadoc 在每个 add API 处点名此约定。

## 5. 事件回放与线程

- **快照迭代**期间监听器允许再操作组件（增删监听/触发新事件）——防御
  拷贝保证迭代稳定
- 广播线程跟随触发线程：ThemeManager.setCurrent 若在后台线程调用，
  onThemeUpdated 亦在后台执行（库级既有约定，AstTypewriter/AstMarkdown
  同构；如需统一收口应在 ThemeManager 广播层 EDT 化——已入债务池）

## 6. 不变式清单

| 不变式 | 锚 |
|---|---|
| add 幂等（身份 ==）；null 忽略 | WeakListenerList.add |
| snapshot 即清理（死引用就地移除） | snapshot() 迭代体 |
| 广播异常隔离 + 日志附监听器类名 | fireThemeChanged（B7） |
| 构造注册 / 出层摘除 / 重挂恢复 / dispose 终局 | AstAbstractComponent 四点 |
| dispose 后 addNotify 不重挂 | 基类 `if (disposed) return`（A1） |
| 弱引用 = 调用方保持强引用 | 各 add API javadoc |

## 7. 小结

WeakListenerList 把「监听器管理」从散落的手工代码收敛为一个有明确语义
的容器（弱引用 + 身份查重 + 全同步 + 快照迭代），三段式生命周期把
「何时注册/何时摘除/何时终局」从组件自由发挥收敛为基类统一契约。
104 行 + 基类四点 = 全库监听管理的全部复杂度。
