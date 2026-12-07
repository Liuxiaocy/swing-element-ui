# 组件级监听器改为强引用 实施计划（批次一 · 子项目 2）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 组件级事件监听器改为强引用持有，匿名 lambda 直接传入不再被垃圾回收静默吞掉；弱引用只保留给两个进程级注册表。

**Architecture:** 新增 `org.swelement.core.ListenerList`（方法集与 `WeakListenerList` 相同），65 处组件实例字段用脚本改声明类型，广播循环不动。依赖「GC 之后不再回调」的 4 处自检反转成「GC 之后仍然回调」。注释、演示页里的强持写法、文档随之后续清理。

**Tech Stack:** Java 8、JUnit 4（`lib/junit-4.13.2.jar`）、Python 3（一次性迁移脚本）。

**Spec:** `docs/superpowers/specs/2026-12-07-standards-revision-and-remediation-design.md` §3.1、§5「批次一 · 2」；规范 `docs/superpowers/specs/component-design-guidelines.md` §8。

## Global Constraints

- JDK 8 是基准工具链。迭代用 `python tools/quick-checks.py`；提交前必须跑全量门禁 `python tools/run-checks.py`（约 9 分钟，后台运行，看输出最后一行 `ALL N CHECKS PASSED`）。
- **不按任务单独提交。** 各任务只做针对性验证，由最后的任务统一跑门禁、统一提交。
- Java 源文件多为 CRLF。批量改动一律用 Python **按字节读写**（`open(p,'rb')` / `open(p,'wb')`），不要用会改换行符的工具。小改动用 Edit 工具时只替换行内文本，不要跨行匹配。
- Shell 里用 `python`，不要用 `python3`。改中文内容时打印用 `sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')`。
- 不要结束任何不是自己启动的 Java 进程，尤其不要碰 `org.swelement.mcp.McpServer`。
- **新增检查写成 JUnit**，放在 `test/java` 下与被测类同包，不放类内 `selfCheck`（规范 §12.1）。已有的 `selfCheck` 可以修改其中的断言。测试类命名沿用现有测试的 `<类名>Test` 约定（`run-checks.py --junit` 按 `*Test.class` 发现）。规范 §12.1 写的 `<类名>Check` 与此不符，留给「测试分离第 0 期」的计划去改，本计划不动规范这一条。
- Markdown 文件同样按字节读写、保持原有换行符（多数是 CRLF，`docs/decision-log.md` 和 `README.md` 是 LF）。
- JUnit 由 `python tools/run-checks.py --junit` 运行，**不带 `-ea`**，测试必须用 `org.junit.Assert` 的断言，不能用 `assert`。
- 提交格式 `<type>(<scope>): 中文描述`，在 main 上提交，不推送。
- 不要扩大范围：用 `ArrayList` 或 `EventListenerList` 保存监听器的组件（`AstButton`、`AstCloseButton`、chart 包的数据模型等）本来就是强引用，本计划不动它们。唯一例外是任务 4 的 `AstPagination`。

## 背景事实（实现时不要偏离）

- 全库 67 处 `new WeakListenerList<...>`，分布在 51 个文件。其中 **2 处是进程级注册表，必须保持弱引用**：
  - `src/org/swelement/core/theme/ThemeManager.java:51`（静态 `listeners`）
  - `src/org/swelement/framework/util/AstMessages.java:3401`（静态 `localeListeners`）

  原因：`AstAbstractComponent` 在构造和 `addNotify` 时把**每个组件实例**注册进这两张表，强引用会让从未上屏的组件永远回收不了。
- 其余 **65 处（49 个文件）全是组件或组件内部类的实例字段**，改成强引用安全：持有者持有自己的监听器，持有者被回收时一起回收。其中有 3 处曾被标为「边界」——`AstShellPage`（常驻外壳）、`AstCheckbox.Group`、`AstRadio.Group`——它们同样属于「持有者持有自己的监听器」，按本计划一起改。常驻对象上重复注册的调用方要自己注销，这与原生 Swing 相同。
- `WeakListenerList` 的 API 使用情况：`snapshot()`、`remove()`、`add()` 在产品代码里大量使用；`liveCount()` 在产品代码里有 5 处（`AstFloatField:158`、`AstForm:873`、`AstInput:268`、`AstTable:1718`、`AstTree:323`）；`contains()` 1 处（`AstCarousel:334`）；`clear()` 2 处（`AstMentions:340`、`AstStatistic:101`）。所以 `ListenerList` 必须保持全部六个方法。
- 依赖「GC 后不再回调」的自检有 4 处：`AstInputNumber`（A5 GC 哨兵钉）、`AstCarousel`（T3 GC 反钉）、`AstChart`（⑬ 反钉4）、`AstFilterBar`（⑸b，依赖强持字段）。`ThemeManager` 和 `AstMessages` 里的 GC 钉描述的是进程级注册表，**保持不动**。
- **存量注册口的 null 口径不变。** 这些口现在就不统一：`AstTable` 的行点击口是「null 抛 IAE」，`AstUpload`、`AstForm` 等的 javadoc 写的是「null 忽略」，而且自检有钉。迁移只换容器，不改任何口的入参行为，所以 `ListenerList.add(null)` 和 `WeakListenerList` 一样忽略 null。规范 §8.1 的「`add(null)` 抛 IAE」约束的是新增注册口，任务 6 把这一点在规范里写明。各口广播循环里已有的逐监听器异常隔离（如 `AstForm.fireFieldChange`）同样不动。
- **库内跨组件注册已逐个看过生命周期**（监听方比被监听组件短命又不注销的写法，在强引用下会变成泄漏）：`AstFilterBar` → `AstInput`、`AstForm` → 字段输入组件、`AstDynamicForm` → `AstUpload`、`AstChatList` → 气泡、各组合页 → `AstPagination`。被监听的组件都归注册方所有，或者注册方活得更短，没有问题。唯一要补的是 `AstForm`：它的输入组件是调用方传入的，字段摘除后调用方往往还持有它，适配器必须主动注销（任务 4 Step 4）。

## 文件结构

| 文件 | 职责 | 任务 |
|---|---|---|
| `src/org/swelement/core/ListenerList.java`（新） | 强引用监听器容器 | 1 |
| `test/java/org/swelement/core/ListenerListTest.java`（新） | 容器的 JUnit 检查 | 1 |
| `run-tests.bat` | 两个硬编码列表各加一项 | 1 |
| 49 个带实例注册表的 Java 文件 | 声明类型 `WeakListenerList` → `ListenerList` | 2 |
| `SelfCheckBase.java`、`AstInputNumber.java`、`AstCarousel.java`、`AstChart.java`、`AstFilterBar.java` | GC 自检反转 | 3 |
| 约 50 个库文件、`AstFilterBar`、`AstForm`、`AstPagination`、`AstDynamicForm`、`WeakListenerList` | 注释改写、强持字段删除、`AstForm` 摘除注销、分页监听迁移 | 4 |
| `test/java/org/swelement/ui/AstFormFieldChangeTest.java`（新） | 字段摘除后适配器不再触发的检查 | 4 |
| `src/org/swelement/demo/**`（10 个文件） | 删除为绕开弱引用写的强持代码 | 5 |
| 59 篇组件文档、`docs/api`、教程、deep-dive、规范、决策日志、CHANGELOG | 文档对齐 | 6 |

---

### Task 1: `ListenerList` 与它的 JUnit 检查

**Files:**
- Create: `src/org/swelement/core/ListenerList.java`、`test/java/org/swelement/core/ListenerListTest.java`
- Modify: `run-tests.bat:17` 与 `:24`（两个硬编码列表）

**Interfaces:**
- Produces: `public final class org.swelement.core.ListenerList<T>`，方法 `add(T)`、`remove(T)`、`clear()`、`snapshot()`、`contains(T)`、`liveCount()`，签名与 `WeakListenerList` 逐一相同。任务 2 的迁移依赖这一点。

- [ ] **Step 1: 先写 JUnit 检查**

`test/java/org/swelement/core/ListenerListTest.java`：

```java
package org.swelement.core;

import java.lang.ref.WeakReference;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * ListenerList 的检查（开发规范 §12.1：新增检查写成 JUnit，不放类内 selfCheck）。
 * 门禁用 JUnitCore 运行且不带 -ea，所以一律用 Assert 断言。
 */
public class ListenerListTest {

    @Test
    public void firesInRegistrationOrderAndDedupesByIdentity() {
        ListenerList<StringBuilder> l = new ListenerList<StringBuilder>();
        StringBuilder a = new StringBuilder("a");
        l.add(a);
        l.add(a);                       // 同一实例重复注册：幂等
        l.add(new StringBuilder("b"));
        assertEquals(2, l.liveCount());
        List<StringBuilder> snap = l.snapshot();
        assertSame(a, snap.get(0));
        assertEquals("b", snap.get(1).toString());
    }

    @Test
    public void equalButDistinctInstancesAreBothKept() {
        ListenerList<String> l = new ListenerList<String>();
        l.add("x");
        l.add(new String("x"));         // equals 相等但不是同一实例：都保留
        assertEquals(2, l.liveCount());
    }

    @Test
    public void removeAndNullHandling() {
        ListenerList<String> l = new ListenerList<String>();
        l.add(null);                    // 容器忽略 null（组件层的 add 口自己抛 IAE）
        assertEquals(0, l.liveCount());
        l.add("a");
        assertTrue(l.contains("a"));
        l.remove("a");
        l.remove("a");                  // 未注册：什么也不做
        l.remove(null);
        assertFalse(l.contains("a"));
        assertEquals(0, l.liveCount());
    }

    @Test
    public void snapshotIsDefensiveCopy() {
        ListenerList<String> l = new ListenerList<String>();
        l.add("a");
        List<String> snap = l.snapshot();
        snap.add("b");                  // 改快照不影响表
        assertEquals(1, l.liveCount());
        l.clear();
        assertEquals(0, l.liveCount());
    }

    @Test
    public void anonymousListenerWithoutExternalReferenceSurvivesGc() {
        // 弱引用出问题的正是这种写法：匿名 lambda 直接传入，没有任何外部引用
        final int[] hits = {0};
        ListenerList<Runnable> l = new ListenerList<Runnable>();
        l.add(() -> hits[0]++);
        forceGc();
        for (Runnable r : l.snapshot()) {
            r.run();
        }
        assertEquals("组件强引用持有监听器，GC 之后仍应回调", 1, hits[0]);
    }

    @Test
    public void ownerWithStrongListenerIsCollectableOnceUnreachable() {
        // 强引用的方向是「持有者 → 监听器」：持有者被丢弃后两者一起回收，不泄漏
        WeakReference<Object> owner = newOwnerWithListener();
        for (int i = 0; i < 100 && owner.get() != null; i++) {
            System.gc();
            sleep(5);
        }
        assertNull("持有者不可达后应连同其监听器一起被回收", owner.get());
    }

    private static WeakReference<Object> newOwnerWithListener() {
        ListenerList<Runnable> l = new ListenerList<Runnable>();
        l.add(() -> { });
        return new WeakReference<Object>(l);
    }

    private static void forceGc() {
        WeakReference<Object> canary = newCanary();
        for (int i = 0; i < 100 && canary.get() != null; i++) {
            System.gc();
            sleep(5);
        }
        assertNull("GC 哨兵应出表（System.gc 未生效则本用例失去意义）", canary.get());
    }

    private static WeakReference<Object> newCanary() {
        return new WeakReference<Object>(new Object());
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
```

- [ ] **Step 2: 运行，确认它因为类不存在而失败**

```bash
cd "/d/Program Files/code/swing-element-ui"
J="/c/Program Files/Java/jdk1.8.0_311/bin"
"$J/javac" -encoding UTF-8 -cp "out;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" -d out-test test/java/org/swelement/core/ListenerListTest.java 2>&1 | head -8
```

预期：编译失败，报 `找不到符号: 类 ListenerList`。

- [ ] **Step 3: 实现 `ListenerList`**

`src/org/swelement/core/ListenerList.java`：

```java
package org.swelement.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 强引用监听器注册表（开发规范 §8.1）。组件级事件一律用它：监听器由组件持有，
 * 组件被回收时一起回收，匿名 lambda 可以直接传入。
 * <p>只有进程级注册表才用 {@link WeakListenerList}（那里的持有者是静态管理器，
 * 强引用会让从未上屏的组件泄漏）。</p>
 *
 * <p>语义不变量：identity 去重幂等注册、快照遍历、全操作 synchronized。
 * 方法集与 {@link WeakListenerList} 逐一相同，迁移时只改声明类型。
 * 监听器异常由广播方处理：组件级广播不逐个捕获，异常沿调用栈冒出。</p>
 *
 * <p>{@code add(null)} 忽略：存量注册口的 javadoc 写明「null 忽略」，容器保持这一口径；
 * 新增注册口在入口自己抛 IllegalArgumentException（开发规范 §8.1）。</p>
 */
public final class ListenerList<T> {
    /** 底层表。 */
    private final List<T> list = new ArrayList<T>();

    /**
     * 注册监听器（null 忽略；identity 去重幂等）。
     *
     * @param l 监听器
     */
    public synchronized void add(T l) {
        if (l == null) {
            return;
        }
        for (T t : list) {
            if (t == l) {
                return;
            }
        }
        list.add(l);
    }

    /**
     * 摘除监听器（null 忽略；幂等）。
     *
     * @param l 监听器
     */
    public synchronized void remove(T l) {
        if (l == null) {
            return;
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i) == l) {
                list.remove(i);
            }
        }
    }

    /** 清空全部。 */
    public synchronized void clear() {
        list.clear();
    }

    /**
     * 监听器快照（与注册序一致的拷贝；广播前取快照，回调里增删监听器不影响本次遍历）。
     *
     * @return 监听器列表（拷贝）
     */
    public synchronized List<T> snapshot() {
        return new ArrayList<T>(list);
    }

    /**
     * 是否含指定监听器（identity）。
     *
     * @param l 监听器
     * @return 含该实例返回 true
     */
    public synchronized boolean contains(T l) {
        if (l == null) {
            return false;
        }
        for (T t : list) {
            if (t == l) {
                return true;
            }
        }
        return false;
    }

    /**
     * 监听器数。方法名沿用 WeakListenerList 的叫法，保持两者 API 一致。
     *
     * @return 数量
     */
    public synchronized int liveCount() {
        return list.size();
    }
}
```

- [ ] **Step 4: 运行，确认通过**

```bash
"$J/javac" -encoding UTF-8 -d out src/org/swelement/core/ListenerList.java
"$J/javac" -encoding UTF-8 -cp "out;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" -d out-test test/java/org/swelement/core/ListenerListTest.java
"$J/java" -cp "out;out-test;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" org.junit.runner.JUnitCore org.swelement.core.ListenerListTest
```

预期最后一行是 `OK (6 tests)`。

- [ ] **Step 5: 把测试类加进 `run-tests.bat` 的两个列表**

用 Python 按字节改（保持 CRLF）：

```bash
python - <<'EOF'
p = 'run-tests.bat'
s = open(p, 'rb').read().decode('utf-8')
a = r'test\java\org\swelement\core\EasingTest.java'
b = 'org.swelement.core.EasingTest'
assert s.count(a) == 1 and s.count(b) == 1, (s.count(a), s.count(b))
s = s.replace(a, a + r' test\java\org\swelement\core\ListenerListTest.java')
s = s.replace(b, b + ' org.swelement.core.ListenerListTest')
open(p, 'wb').write(s.encode('utf-8'))
print('run-tests.bat updated')
EOF
cmd //c run-tests.bat
python tools/run-checks.py --junit 2>&1 | tail -3
```

预期：两个入口都通过，`--junit` 的输出里测试数比原来多 6。

---

### Task 2: 65 处注册点迁移

**Files:**
- Modify: `src/` 下含 `new WeakListenerList<...>` 的 49 个文件（`ThemeManager.java`、`AstMessages.java` 除外）
- Create（一次性，不入库）: `tmp-scratch/listener-migrate.py`

**Interfaces:**
- Consumes: 任务 1 的 `ListenerList`。
- Produces: 这 49 个文件里的注册表字段类型都变成 `ListenerList`，广播代码一行不动。

- [ ] **Step 1: 写并运行迁移脚本**

`tmp-scratch/listener-migrate.py`：

```python
# -*- coding: utf-8 -*-
"""一次性迁移：组件级 WeakListenerList → ListenerList。按字节读写，保持 CRLF。"""
import re
import subprocess
import sys

KEEP = {
    'src/org/swelement/core/theme/ThemeManager.java',       # 进程级注册表，保持弱引用
    'src/org/swelement/framework/util/AstMessages.java',    # 进程级注册表，保持弱引用
    'src/org/swelement/core/WeakListenerList.java',         # 容器本身
}
SITE = re.compile(r'new\s+(?:org\.swelement\.core\.)?WeakListenerList\s*<')

files = subprocess.check_output(['git', 'ls-files', 'src/*.java']).decode('utf-8').split('\n')
changed, sites = [], 0
for f in files:
    if not f or f in KEEP or '/demo/' in f or '/agent/' in f:
        continue
    raw = open(f, 'rb').read()
    if b'WeakListenerList' not in raw:
        continue
    text = raw.decode('utf-8')
    n = len(SITE.findall(text))
    if n == 0:
        continue                     # 只在注释里提到，没有实例注册表：留给任务 4
    sites += n
    text = text.replace('org.swelement.core.WeakListenerList', 'org.swelement.core.ListenerList')
    text = re.sub(r'\bWeakListenerList\b', 'ListenerList', text)
    open(f, 'wb').write(text.encode('utf-8'))
    changed.append((f, n))

print('migrated %d sites in %d files' % (sites, len(changed)))
for f, n in changed:
    print('  %2d  %s' % (n, f))
if input('expected 65 sites / 49 files -- continue? (y/n) ').strip().lower() != 'y':
    sys.exit('aborted; run `git checkout -- src` to roll back')
```

```bash
python tmp-scratch/listener-migrate.py
```

预期第一行是 `migrated 65 sites in 49 files`。数字不对就回答 `n` 中止并汇报。

- [ ] **Step 2: 编译**

```bash
python tools/quick-checks.py 2>&1 | tail -15
```

预期：增量编译通过。自检里会有失败，来自任务 3 要反转的那几处（`AstInputNumber`、`AstCarousel`、`AstChart`；`AstFilterBar` 不应失败，因为它还有强持字段）。把失败的类名记下来，只允许出现这三类；出现别的类要停下来查原因。

- [ ] **Step 3: 确认只剩两处弱引用**

```bash
grep -rn "WeakListenerList" src --include=*.java | grep -v "/demo/" | grep -v "^src/org/swelement/core/WeakListenerList.java"
```

预期：剩余的每一行都在 `ThemeManager.java`、`AstMessages.java` 里，或是别的文件里**注释**中对这两个注册表的提及。产品代码里不允许还有 `WeakListenerList` 的声明或实例化。

---

### Task 3: 反转依赖弱引用的自检

**Files:**
- Modify: `src/org/swelement/core/SelfCheckBase.java`（`static void selfCheck()` 之前插入两个方法）
- Modify: `src/org/swelement/ui/AstInputNumber.java:1299-1336`
- Modify: `src/org/swelement/ui/AstCarousel.java:948-970`
- Modify: `src/org/swelement/ui/AstChart.java:4141-4155`
- Modify: `src/org/swelement/composite/AstFilterBar.java:721-733`（注释与断言消息）

**Interfaces:**
- Produces: `public static void SelfCheckBase.forceGc()`——促发 GC 直到哨兵出表，证明一次真正的回收已经发生。任务 3 的三处反转和 `AstFilterBar` 之后的改写都用它。

- [ ] **Step 1: `SelfCheckBase` 加 `forceGc`**

在第 125 行 `// === 自检 ===` 之前插入：

```java
    /**
     * 促发 GC 直到哨兵出表，证明一次真正的回收已经发生。
     * 供「GC 之后仍应回调」这类断言做前置：没有它，「GC 后监听器还在」可能只是因为 GC 没发生。
     * 哨兵在独立方法里创建，避免调用帧的栈槽驻留让它收不掉。
     */
    public static void forceGc() {
        java.lang.ref.WeakReference<Object> canary = newCanary();
        for (int i = 0; i < 100 && canary.get() != null; i++) {
            System.gc();   // 建议性回收，循环至哨兵出表（JVM 不保证单次生效）
            try { Thread.sleep(5); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        assert canary.get() == null : "GC 哨兵 100 轮后仍存活，System.gc 未生效";
    }

    /** GC 哨兵（独立方法创建：帧返回即无强引用）。 */
    private static java.lang.ref.WeakReference<Object> newCanary() {
        return new java.lang.ref.WeakReference<Object>(new Object());
    }
```

- [ ] **Step 2: `AstInputNumber` 的 A5 GC 哨兵钉改成强引用钉**

把第 1299–1336 行（从 `// ==================== A5（2026-11-08）：GC 哨兵钉（弱引用失效样板）====================` 到 `a5RegisterWeakAnon` 方法结束）整体替换为：

```java
    // ==================== 监听器强引用钉（2026-12-07，取代 A5 的 GC 哨兵钉）====================

    /**
     * 监听器强引用钉（全库样板一条，钉在本组件）：组件级监听器由组件强引用持有——除注册表外
     * 无强引用的匿名监听器在 GC 之后仍然存活、仍然回调。
     * 判别力：WeakReference 直接指向监听器本体；先经 {@link SelfCheckBase#forceGc()} 确认 GC
     * 确实发生，再断言监听器未被回收且回调计数增加。
     * 注册放独立方法（{@link #registerAnonymousListener}），避免调用帧的栈槽驻留干扰判别。
     */
    private static void strongListenerSelfCheck() {
        AstInputNumber g = new AstInputNumber(0, 100, 1, 0);
        final int[] fired = {0};
        java.lang.ref.WeakReference<java.util.function.Consumer<Double>> kept = registerAnonymousListener(g, fired);
        g.setValue(1d);
        assert fired[0] == 1 : "强引用钉：注册后监听应正常触发";
        org.swelement.core.SelfCheckBase.forceGc();
        assert kept.get() != null : "强引用钉：组件持有监听器，GC 之后不得被回收";
        g.setValue(2d);
        assert fired[0] == 2 : "强引用钉：GC 之后 fire 仍应回调, got " + fired[0];
    }

    /**
     * 注册匿名监听并返回其弱引用哨兵（独立方法：帧返回后监听器没有栈槽强引用驻留，
     * 只剩组件的强引用）。
     */
    private static java.lang.ref.WeakReference<java.util.function.Consumer<Double>> registerAnonymousListener(
            AstInputNumber g, final int[] fired) {
        java.util.function.Consumer<Double> anon = new java.util.function.Consumer<Double>() {
            /** 计数回调。 */
            @Override public void accept(Double v) { fired[0]++; }
        };
        g.addValueListener(anon);
        return new java.lang.ref.WeakReference<java.util.function.Consumer<Double>>(anon);
    }
```

然后把第 882–883 行（注释和调用）改成：

```java
        // ⑥ 监听器强引用钉（全库样板一条，钉在本组件；实现见 strongListenerSelfCheck）
        strongListenerSelfCheck();
```

用 `grep -n "a5Gc\|a5RegisterWeakAnon" src/org/swelement/ui/AstInputNumber.java` 确认没有残留引用。

- [ ] **Step 3: `AstCarousel` 的 T3 GC 反钉改成强引用钉**

第 948–970 行（从注释 `// GC 反钉（A5 弱引用）` 到 `assert gcHits.isEmpty() ...`）整体替换为：

```java
            // 强引用钉（2026-12-07，取代 A5 的 GC 反钉）：唯一的外部强引用置 null + GC
            // → goTo 仍然派发（组件强引用持有监听器；AstChart ⑬ 同款形态）
            final java.util.List<int[]> gcHits = new ArrayList<int[]>();
            final java.util.function.BiConsumer<Integer, Integer>[] gslot =
                    new java.util.function.BiConsumer[1];
            gslot[0] = new java.util.function.BiConsumer<Integer, Integer>() {
                public void accept(Integer o, Integer n) { gcHits.add(new int[]{o, n}); }
            };
            AstCarousel cg = new AstCarousel(makeSlides(2));
            cg.addChangeListener(gslot[0]);
            assert cg.containsChangeListenerForTest(gslot[0]) : "T3 强引用钉前置：注册即在表";
            gslot[0] = null;
            org.swelement.core.SelfCheckBase.forceGc();
            cg.goTo(1);
            assert gcHits.size() == 1
                    : "T3 强引用钉：外部引用置 null 并 GC 之后 goTo 仍应派发, got " + gcHits.size();
```

- [ ] **Step 4: `AstChart` 的 ⑬ 反钉4 改成强引用钉**

第 4141–4155 行（从注释 `// 反钉 4：held 置 null + System.gc()（A5 弱引用钉）` 到它的 `assert hits.size() == 1 ...`）整体替换为：

```java
                    // 强引用钉（2026-12-07，取代 A5 的反钉4）：held 置 null + GC 之后，
                    //     点击仍然派发（组件强引用持有监听器）
                    held[0] = null;
                    org.swelement.core.SelfCheckBase.forceGc();
                    assert weak13.get() != null : "⑬ 强引用钉：组件持有监听器，GC 之后不得被回收";
                    assert selfCheckRobotClick(robot13, probeChart, hitPt.x, hitPt.y,
                            java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 0, 0)
                            : "⑬ 强引用钉 Robot 点击应执行";
                    for (int i = 0; i < 5; i++) pumpEdt();
                    assert hits.size() == 2
                            : "⑬ 强引用钉：外部引用置 null 并 GC 之后点击仍应派发, got " + hits.size();
```

第 4098 行行尾的注释 `// 强持有（held 保命——A5）` 改成 `// held 置 null 后监听器仍由组件持有`。

- [ ] **Step 5: `AstFilterBar` 的 ⑸b 改措辞**

第 721–723 行的注释和第 733、737 行两条断言消息的后半句改为（代码逻辑不变）：

```java
        // ---- ⑸b 接线存活的 GC 钉：AstInput 强引用持有两通道监听，接线 lambda 没有外部引用，
        // GC 之后 TEXT 文本变化/回车仍须触发（canary 出表 = 确有 GC 发生）----
```

第 733 行：
```java
                : "GC 后文本变化仍应触发 onParamsChanged（AstInput 强引用持有接线监听）";
```

第 737 行：
```java
                : "GC 后回车仍应触发 onQuery 恰一次（AstInput 强引用持有接线监听）, got +" + (queryCount[0] - beforeGcQuery);
```

- [ ] **Step 6: 验证三处反转**

```bash
J="/c/Program Files/Java/jdk1.8.0_311/bin"
"$J/java" -ea -cp out org.swelement.core.SelfCheckBase
"$J/java" -ea -cp out org.swelement.ui.AstInputNumber | tail -1
"$J/java" -ea -cp out org.swelement.ui.AstCarousel | tail -1
"$J/java" -ea -cp out org.swelement.ui.AstChart | tail -1
```

（先跑 `python tools/quick-checks.py` 完成增量编译。）预期四条都通过。`AstChart` 的自检会开真实窗口并用 `java.awt.Robot` 点击，耗时较长，属正常。

判别力检查：临时把 `ListenerList.add` 改成用 `WeakReference` 保存再跑 `AstInputNumber`，应当报「强引用钉：组件持有监听器，GC 之后不得被回收」。验证完改回来。

---

### Task 4: 库内注释改写、强持写法收口、`AstForm` 摘除注销、`AstPagination` 迁移

**Files:**
- Modify: `src/org/swelement/**` 下约 50 个文件的注释（清单见 Step 1）
- Modify: `src/org/swelement/composite/AstFilterBar.java:163-166`、`301-307`、`548`
- Modify: `src/org/swelement/ui/AstForm.java:779-784`、`840-855`、`866-871`、`886-941`、`970-978`、`1372-1374`、`2557`、`2578`
- Create: `test/java/org/swelement/ui/AstFormFieldChangeTest.java`
- Modify: `run-tests.bat:17` 与 `:24`
- Modify: `src/org/swelement/ui/AstPagination.java:68`、`276`、`284-290`
- Modify: `src/org/swelement/ui/AstDynamicForm.java:539-546`、`562`、`1039`
- Modify: `src/org/swelement/core/WeakListenerList.java:8-19`

任务 2 的脚本把声明里的 `WeakListenerList` 一并改了名，所以迁移后注释里会留下「`ListenerList`（弱引用——匿名 lambda 会被 GC…）」这种自相矛盾的句子，必须逐条改掉。

**Interfaces:**
- Produces: `AstForm` 摘除字段时注销其值变更适配器，由 `AstFormFieldChangeTest` 钉住。

- [ ] **Step 1: 库内注释改写（适合分给子代理按包并行）**

定位命令：

```bash
grep -rnE "弱引用|WeakListenerList|ListenerList|会被 GC|静默失效|保持外部引用|保持引用|强持|保命|弱持有|出表" src/org/swelement --include=*.java | grep -v "/demo/" | grep -v "/agent/" | cut -c1-200
```

需要改的文件和相关行。行号以任务 2 之后为准；`AstInputNumber`、`AstCarousel`、`AstChart`、`SelfCheckBase` 被任务 3 改过，改动点之后的行号有偏移，以内容定位。

| 文件（`src/org/swelement/` 下） | 相关行 |
|---|---|
| `composite/AstFilterBar.java` | 548（其余行由 Step 3 和任务 3 Step 5 处理） |
| `composite/AstShellPage.java` | 62、224 |
| `framework/util/TextFieldSupport.java` | 19 |
| `ui/AstAlarmPanel.java` | 75、199–201、381、384、385、1226 |
| `ui/AstAlert.java` | 92、93、97、223、227、577 |
| `ui/AstBreadcrumb.java` | 34、54–56 |
| `ui/AstCalendar.java` | 25、63–68、248、249 |
| `ui/AstCalendarHeatmap.java` | 175、177、180、181、230、838 |
| `ui/AstCarousel.java` | 297、299、300、309、310、610、612、613、896、901、1011、1183（任务 3 已处理原 948 起的那一段） |
| `ui/AstCascader.java` | 41、171–173 |
| `ui/AstChart.java` | 802、805、806、808、4061、4334（任务 3 已处理原 4098、4141 起的那几行） |
| `ui/AstChatList.java` | 73、143–146、377 |
| `ui/AstCheckbox.java` | 240–242、253、306、317、318、404、876 |
| `ui/AstCollapse.java` | 34–36 |
| `ui/AstColorPicker.java` | 58–60 |
| `ui/AstControlChart.java` | 82、83、171、172、176、177、440、447、448 |
| `ui/AstDatePicker.java` | 31、77–79 |
| `ui/AstFloatField.java` | 38、40、392、398、418、419、426 |
| `ui/AstForm.java` | 2557（其余行由 Step 4 处理） |
| `ui/AstFunnel.java` | 269、273、274、510 |
| `ui/AstGantt.java` | 139–141、388、390、392、2236 |
| `ui/AstHeatmap.java` | 411、424、425、427、774、865 |
| `ui/AstImage.java` | 76、77、248、249 |
| `ui/AstInput.java` | 641、686、694、1839、1887、1902 |
| `ui/AstInputNumber.java` | 25、39、75–77 以及 `selfCheck` 里原 1203 行那条（任务 3 已处理原 1299 起的那一段） |
| `ui/AstMarkdown.java` | 88–90、965 |
| `ui/AstMentions.java` | 71–78、334、335、845 |
| `ui/AstPageHeader.java` | 29、30、37、57、58、84、198 |
| `ui/AstRadio.java` | 183、184、553 |
| `ui/AstRate.java` | 23、38–40 |
| `ui/AstSankey.java` | 307–314、871、939 |
| `ui/AstScanField.java` | 47、65–67 |
| `ui/AstSearchInput.java` | 36、48–50 |
| `ui/AstStatistic.java` | 86–88、94、95 |
| `ui/AstSteps.java` | 52、53、112–117、337、1636 |
| `ui/AstStyledLabel.java` | 323–325、710 |
| `ui/AstSwitch.java` | 59、113–115、126 |
| `ui/AstTable.java` | 1692、1693、1971、1974、1981、1988 |
| `ui/AstTabs.java` | 463、466、467、1556 |
| `ui/AstTextArea.java` | 298 |
| `ui/AstTimePicker.java` | 27、44、93–98、261、1456 |
| `ui/AstTimeline.java` | 286、288、289、1400 |
| `ui/AstTransfer.java` | 27、68–70 |
| `ui/AstTree.java` | 35、164–172 |
| `ui/AstTreeSelect.java` | 208、211 |
| `ui/AstTreemap.java` | 129、130、132、135、141、142、293、295、298、299、883 |
| `ui/AstTypewriter.java` | 45、73、74、351 |
| `ui/AstUpload.java` | 321–325、517、518、623–625、2712、2789、2814、2987 |
| `ui/AstWaferMap.java` | 673、675、678、679、1318 |
| `ui/AstWizard.java` | 38、101–103、250 |

**不要动的**（这些行的「弱引用」「静默失效」「出表」说的是别的东西）：

- `composite/AstDeviceMonitorView.java:194`、`composite/DataLoader.java:102`、`core/AnimationManager.java:418`、`core/ElementTheme.java:119`、`framework/MemoryProbe.java:24`、`framework/util/AstBindings.java:44`、`framework/util/PrintUtil.java`（全部）、`ui/AstGauge.java`、`ui/AstLineChart.java`、`ui/AstLoading.java`、`ui/AstRichTooltipManager.java`、`ui/AstTooltip.java`、`ui/AstTableCore.java`（全部）、`ui/AstTree.java:527`、`ui/AstTable.java:2407/2612/3936/4696`、`ui/AstTreeSelect.java:109/966`。
- `framework/HoverRelay.java`（hover 中继自己的弱引用）。
- `framework/AstAbstractComponent.java:455-456`（讲的是 `ThemeManager`、`AstMessages` 的全局注册表，本来就是弱引用）。
- `ui/AstChatList.java:434`（`linkRelay` 由组件强持有，说法本来就对）。

改写规则：

1. 注册口 javadoc（`addXxxListener`）：弱引用提示换成 `监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入。` 该口原有的 null 口径描述（「null 忽略」或「null 抛 IAE」）原样保留。
2. 字段 javadoc 里的「A5 弱引用多播——…」：换成 `多播监听（强引用，开发规范 §8.1）。`
3. 类注释和用法示例里的行尾注释（`// 弱引用持有：匿名 lambda 需保持外部引用`）：整段删除。
4. 自检里的保活写法：代码保留，行尾的 `// 强持有（局部 final 保命——A5）`、`// 弱引用持有：局部变量保活`、`// 弱引用表：先存强引用再注册` 一类注释删除。
5. 「A5 弱引用纪律」的整段说明（`AstCarousel` 两处、`AstMentions` 一处）：整段换成一句话——「监听器由组件强引用持有，匿名 lambda 可以直接传入。短命对象监听长命组件时，在销毁时调用 `remove`。」
6. 只改注释，不改任何语句。

几处需要单独处理的：

- `AstTable` 的 `removeRowDoubleClickListener` javadoc（任务 2 后第 1692–1693 行）。「残余：弱引用表中被 GC 回收的死监听不经本方法出表——…」两行说的是弱引用表才有的情形。换成一行：`残余情形已不存在：监听器表是强引用，监听器只会经本方法出表，出表后即按上面的条件卸桥。`
- `AstForm.fireFieldChange` 的 javadoc（第 866–871 行）。其中引用「WeakListenerList javadoc 明文『单监听器异常隔离由消费方在广播循环承担』」的句子，脚本改名后成了错误引用（`ListenerList` 的 javadoc 说的是相反的口径）。把这句改成：`单监听器异常隔离（修复轮 1，存量口径）：照 ThemeManager.fireThemeChanged 先例逐监听器 try/catch + System.err 留痕附监听器类名`，后面「业务监听器抛 RuntimeException 不得…」的原句保留。
- `AstUpload` 第 2789、2987 行和 `AstForm` 第 2578 行的「null 宽容（WeakListenerList 语义）」：改成 `null 宽容（存量口径：ListenerList.add 忽略 null）`。
- `AstChart` 第 4061 行附近的「+ A5 弱引用多播」：改成「+ 强引用多播」。

改完后的验收：再跑一遍定位命令。`弱引用`、`GC`、`弱表` 这些词在产品代码里只应出现在 `ThemeManager.java`、`AstMessages.java`、`WeakListenerList.java` 三个文件和上面「不要动的」清单所列的位置。`AstFilterBar`、`AstCarousel` 里自检段讲 GC 钉的注释属于正常保留。

并行拆分建议：`ui` 包按文件名顺序三等分给三个子代理，`composite`、`framework`、`core` 给第四个。`AstForm`、`AstPagination`、`AstDynamicForm`、`AstFilterBar`、`WeakListenerList` 不在并行范围内，由 Step 2–6 处理。

- [ ] **Step 2: `WeakListenerList` 的类注释**

`src/org/swelement/core/WeakListenerList.java` 第 9–12 行：

```java
 * 弱引用监听器注册表（A1 dispose 生命周期 · spec 2026-10-26-dispose-lifecycle §2.1）。
 * <p>防呆兜底层：除本表外无任何强引用的监听器（离屏构造、业务侧已弃用的组件）随 GC 自动出表；
 * <b>活</b>监听器（可从窗口树/业务字段强达）的弱引用始终存活，广播语义与强引用表逐字一致。
 * 与显式注销（removeNotify/dispose）构成双轨：weak 兜底防漏，显式注销保证时序确定。</p>
```

改成：

```java
 * 弱引用监听器注册表，只用于进程级注册表（{@code ThemeManager} 的主题监听、{@code AstMessages}
 * 的语言监听——开发规范 §8.2）。这两处的持有者是静态管理器，与进程同寿，而每个组件在构造时
 * 就向它们注册，强引用会让从未上屏的组件永远回收不了。
 * <p>防呆兜底层：除本表外无任何强引用的监听器（离屏构造、业务侧已弃用的组件）随 GC 自动出表；
 * <b>活</b>监听器（可从窗口树/业务字段强达）的弱引用始终存活，广播语义与强引用表逐字一致。
 * 与显式注销（removeNotify/dispose）构成双轨：weak 兜底防漏，显式注销保证时序确定。</p>
 * <p>组件级事件一律用 {@link ListenerList}（强引用）：匿名 lambda 直接传入不会被垃圾回收
 * 静默吞掉。历史与取舍见决策日志 D27。</p>
```

后面「语义不变量」「内部工具，无独立门禁条目——覆盖经两个消费方（ThemeManager/AstMessages）自检」两段保留，说法仍然成立。

- [ ] **Step 3: 删除 `AstFilterBar` 的强持字段**

`AstFilterBar` 现在靠 `textWiredListeners` 钉住两个 lambda 的生命周期。监听器改强引用之后这个字段多余，而且它只增不减。

- 删除第 163–166 行（javadoc 和字段）。
- 第 301–302 行的方法注释改为一行：`/** TEXT/NUMBER 控件接线（经 AstInput 公开通道；监听器由 AstInput 强引用持有）。 */`
- 删除第 306–307 行（`textWiredListeners.add(onChange);` 和 `textWiredListeners.add(onSubmit);`）。
- 第 548 行 javadoc 里的「A1 接线强持（GC 后文本变化/回车仍触发）」改成「接线存活的 GC 钉（GC 后文本变化/回车仍触发）」。

`List`、`ArrayList` 的 import 在别处仍有使用，不用动。改完执行 `grep -n "textWiredListeners" src/org/swelement/composite/AstFilterBar.java`，预期没有输出。

- [ ] **Step 4: `AstForm` 摘除字段时注销适配器（先写失败测试）**

`AstForm.FormField` 用 `changeAdapters` 强持挂在子输入组件上的适配器，靠它对抗弱引用。输入组件是调用方传给 `addField` 的，字段摘除后调用方往往还持有它。弱引用时适配器靠 GC 清出；改强引用后会一直挂着，已摘除的字段继续触发值变更回调。所以字段行改为登记注销动作，摘除时执行。

先写测试 `test/java/org/swelement/ui/AstFormFieldChangeTest.java`：

```java
package org.swelement.ui;

import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * AstForm 字段值变更适配器的检查（开发规范 §12.1）。
 * 监听器表改为强引用之后，适配器会一直挂在输入组件上，所以字段摘除时必须主动注销。
 */
public class AstFormFieldChangeTest {

    @Test
    public void changeOnFieldFiresListenerWithLabelAndValue() throws Exception {
        final AstForm form = new AstForm();
        final AstInput in = new AstInput();
        final List<String> hits = new ArrayList<String>();
        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            form.addField("姓名", in);
            form.addFieldChangeListener(new java.util.function.BiConsumer<String, String>() {
                public void accept(String label, String value) { hits.add(label + "=" + value); }
            });
            in.setText("张三");
        }});
        assertEquals(1, hits.size());
        assertEquals("姓名=张三", hits.get(0));
    }

    @Test
    public void removedFieldStopsFiringEvenIfCallerKeepsTheInput() throws Exception {
        final AstForm form = new AstForm();
        final AstInput in = new AstInput();
        final List<String> hits = new ArrayList<String>();
        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            form.addField("姓名", in);
            form.addFieldChangeListener(new java.util.function.BiConsumer<String, String>() {
                public void accept(String label, String value) { hits.add(label + "=" + value); }
            });
            form.removeField("姓名");
            in.setText("李四");     // 调用方自己创建的输入组件，摘除字段后仍在手里
        }});
        assertTrue("字段摘除后调用方仍持有输入组件，改值不得再触发字段变更回调, got " + hits, hits.isEmpty());
    }
}
```

把它加进 `run-tests.bat` 的两个列表：

```bash
python - <<'EOF'
p = 'run-tests.bat'
s = open(p, 'rb').read().decode('utf-8')
a = r'test\java\org\swelement\core\ListenerListTest.java'
b = 'org.swelement.core.ListenerListTest'
assert s.count(a) == 1 and s.count(b) == 1, (s.count(a), s.count(b))
s = s.replace(a, a + r' test\java\org\swelement\ui\AstFormFieldChangeTest.java')
s = s.replace(b, b + ' org.swelement.ui.AstFormFieldChangeTest')
open(p, 'wb').write(s.encode('utf-8'))
print('run-tests.bat updated')
EOF
```

运行，确认第二个用例失败（此时监听器表已是强引用，但没有注销动作）：

```bash
J="/c/Program Files/Java/jdk1.8.0_311/bin"
"$J/javac" -encoding UTF-8 -cp "out;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" -d out-test test/java/org/swelement/ui/AstFormFieldChangeTest.java
"$J/java" -cp "out;out-test;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" org.junit.runner.JUnitCore org.swelement.ui.AstFormFieldChangeTest 2>&1 | tail -12
```

预期：`removedFieldStopsFiringEvenIfCallerKeepsTheInput` 失败，消息里有 `got [姓名=李四]`；第一个用例通过。

然后实现。`src/org/swelement/ui/AstForm.java`：

1. 第 1372–1374 行的字段换成：

```java
        /** 值变更适配器的注销动作（addField 时登记，字段摘除时执行；见 {@link #mountFieldChangeAdapters}）。 */
        final List<Runnable> changeAdapterRemovers = new ArrayList<Runnable>();
```

2. 第 886–893 行（`mountFieldChangeAdapters` 的 javadoc）换成：

```java
    /**
     * addField 时按字段件类型挂载值变更适配器（W13-T1 适配表，表面见
     * {@link #addFieldChangeListener} javadoc）。未命中适配表的类型不挂（裸件/未适配件
     * 不触发——javadoc 口径）。适配器由输入组件强引用持有；字段行记下注销动作，
     * 摘除字段时经 {@link #unmountFieldChangeAdapters} 逐一注销——调用方在摘除后
     * 仍持有输入组件并改值，不会再触发已摘除字段的回调。
     *
     * @param f 字段行（非 null）
     */
```

3. 方法体的七个类型分支逐个改：先把输入组件取成 `final` 局部变量，注册之后登记一行注销动作，并删掉原来的 `f.changeAdapters.add(a);`。第一个分支改完是这样，其余六个同理（`AstAutoComplete` 分支取 `((AstAutoComplete) in).getInput()`；`AstTriStateCheckBox` 是 `addItemListener` / `removeItemListener`；`AstRate` 是 `addValueListener` / `removeValueListener`）：

```java
        if (in instanceof AstInput) {
            final AstInput src = (AstInput) in;
            java.util.function.Consumer<String> a = new java.util.function.Consumer<String>() {
                public void accept(String v) { fireFieldChange(f); }
            };
            src.addChangeListener(a);
            f.changeAdapterRemovers.add(new Runnable() { public void run() { src.removeChangeListener(a); } });
        } else if (in instanceof AstTextArea) {
```

4. 在 `mountFieldChangeAdapters` 方法之后加上：

```java
    /** 摘除字段时注销其值变更适配器（与 {@link #mountFieldChangeAdapters} 登记的注销动作一一对应）。 */
    private static void unmountFieldChangeAdapters(FormField f) {
        for (Runnable r : f.changeAdapterRemovers) r.run();
        f.changeAdapterRemovers.clear();
    }
```

5. `removeFormField`（第 971 行起）的第一条语句之前加 `unmountFieldChangeAdapters(f);`，并把方法注释改为 `/** 摘除单个字段的内部路径：注销适配器 + fields 列表 + fieldsGrid 行 + 错误态；自适应标签宽重算。 */`。

6. 三处 javadoc：
   - 第 779–780 行：`字段值变更监听器表（强引用：null 忽略 + identity 去重幂等 + 全操作 synchronized；匿名 lambda 可以直接传入）。`
   - 第 842–844 行的 `<li>`：`监听器经 {@link org.swelement.core.ListenerList} 强引用持有（null 忽略、identity 去重幂等）——匿名 lambda 可以直接传入，由表单持有；`
   - 第 851–853 行：把「摘除字段后其适配器随行失去强引用，组件侧弱引用表自然清出」改成「摘除字段时注销其适配器——摘除后调用方即使仍持有输入组件并改值，也不再触发本回调」。

7. 第 2557 行行尾的 `// 弱引用表：先存强引用再注册（库内 B6/A5 同口径）` 删除；第 2578 行按 Step 1 的单独处理项改。

改完执行 `grep -n "changeAdapters" src/org/swelement/ui/AstForm.java`，预期没有输出。再跑上面的编译和运行命令，预期 `OK (2 tests)`。

- [ ] **Step 5: `AstPagination` 迁到 `ListenerList`**

`src/org/swelement/ui/AstPagination.java`。

第 68 行改为：

```java
    private final org.swelement.core.ListenerList<IntConsumer> listeners = new org.swelement.core.ListenerList<IntConsumer>();
```

第 276 行改为：

```java
        for (IntConsumer l : listeners.snapshot()) l.accept(current);
```

第 284–290 行改为：

```java
    /**
     * 添加页码变更监听器（函数式接口；监听器由组件强引用持有，匿名 lambda 可以直接传入）。
     * <p>当当前页码变化时，回调将接收新的页码值。</p>
     *
     * @param l 监听器，接收页码 int 值
     * @throws IllegalArgumentException l 为 null
     */
    public void addPageChangeListener(IntConsumer l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        listeners.add(l);
    }
```

这是行为变更：以前 `addPageChangeListener(null)` 不报错，等到翻页时才抛 `NullPointerException`；现在注册时就抛 `IllegalArgumentException`。任务 6 的 CHANGELOG 要记一笔。

`removePageChangeListener`（第 300 行）不用改。第 69 行 `pageSizeListeners` 的 javadoc 和第 227 行的注册口说明按 Step 1 的规则改。

- [ ] **Step 6: `AstDynamicForm` 的注释**

`UploadFieldCell.queueListener` 的 javadoc（第 539–546 行）里「字段行强持有——{@code removeListeners} 为弱引用表，匿名实例无外部强引用会被 GC 后静默出表，A5 纪律」这一句删掉，保留「同一实例双口注册」的说明。第 562 行行尾注释改成 `// onRemoved 路（只广播 removeListeners 注册口）`。第 1039 行行尾的 `// 弱引用表：先存强引用再注册` 删除。字段本身保留：同一个实例要注册两次，需要这个引用。

- [ ] **Step 7: 验证**

```bash
python tools/quick-checks.py 2>&1 | tail -12
"$J/java" -ea -cp out org.swelement.composite.AstFilterBar | tail -1
"$J/java" -ea -cp out org.swelement.ui.AstForm | tail -1
"$J/java" -ea -cp out org.swelement.ui.AstPagination | tail -1
python tools/run-checks.py --junit 2>&1 | tail -3
```

预期全部通过，JUnit 的测试数比任务 1 结束时多 2。

---

### Task 5: 演示页里删除为绕开弱引用写的强持代码

**Files:**
- Modify: `src/org/swelement/demo/ComponentShowcase.java`、`src/org/swelement/demo/showcase/{Input,Data,Chart,Feedback,Nav,Other,Basic,Composite}Pages.java`、`src/org/swelement/demo/showcase/ShowcaseKit.java`

演示页里有 74 处 `putClientProperty` 只为强持监听器（注释写的是「A5 弱引用纪律：client property 挂事件源强持」），另有约 86 行相关注释。监听器改强引用后，这些写法不再必要，而且作为面向使用者的示例，它们示范的是错误的心智模型。适合分给子代理按文件并行做。

- [ ] **Step 1: 定位**

```bash
grep -rnE "putClientProperty|弱引用|A5|保持外部引用|匿名 lambda|强持|保命" src/org/swelement/demo --include=*.java
```

- [ ] **Step 2: 逐处清理**

规则：

1. 只为强持监听器而存在的 `xxx.putClientProperty("<key>", <listener>)`：删掉这一行。如果监听器原来先存进局部变量再注册，改成直接把 lambda 传给 `addXxxListener`；如果同一个监听器实例要注册两次或之后还要注销，保留局部变量。
2. `AstCheckbox.Group`、`AstRadio.Group` 这类非 `JComponent` 的持有者，原来「挂在首个成员上的 client property」同样删除，直接注册。
3. 注释里解释弱引用纪律的句子删除或改成中性说明。
4. **保留** `ComponentShowcase.java` 里的静态字段 `LOCALE_REBUILD` 和 `THEME_REBUILD`：它们强持的是 `ThemeManager`、`AstMessages` 这两个进程级注册表的监听器，那两处仍然是弱引用。
5. **保留** 与监听器无关的 `putClientProperty`（例如 `AstDrawer` 的 `RESIZE_LISTENER_KEY`、玻璃卡与遮罩的标记）。
6. `ShowcaseKit.java` 第 265–267 行是生成样板代码的字符串，里面的弱引用说明也要改。
7. 不改任何行为：演示页的功能、回显、联动都必须和改前一致。

- [ ] **Step 3: 验证**

```bash
python tools/quick-checks.py 2>&1 | tail -12
```

`ComponentShowcase` 的自检会构建全部演示页，是这步的主要保护。预期通过。

---

### Task 6: 文档对齐、全量门禁、提交

**Files:**
- Modify: `docs/components/*.md`（59 篇）、`docs/api/input-select-tree.md`、`docs/api/table.md`、`docs/tutorial/04-form-deep-dive.md`、`05-data-table.md`、`09-advanced.md`
- Modify: `docs/deep-dive/listener-lifecycle.md`、`docs/deep-dive/README.md:17`
- Modify: `docs/superpowers/specs/component-design-guidelines.md` §8、`docs/decision-log.md`（D27 末尾）、`CHANGELOG.md`

- [ ] **Step 1: 组件文档与 API 文档**

定位：

```bash
grep -rnE "弱引用|WeakListenerList|保持引用|强持|静默失效|A5" docs/components docs/api docs/tutorial | cut -c1-160
```

对每一处：

1. API 表里对 `addXxxListener` 的说明，把「弱引用多播，匿名 lambda 需保持外部引用」换成「监听器由组件强引用持有，匿名 lambda 可直接传入」。
2. 「A5 持有纪律」之类的段落：整段换成一句话——「监听器由组件强引用持有，匿名 lambda 可以直接传入。短命对象监听长命组件时，在销毁时调用 `remove`。」如果该段落在讲别的主题，只删掉其中关于弱引用的句子。
3. 只改散文和注释，**不要动代码块里的语句**——示例代码会被 `DocSnippetCheck` 真编译。代码块里的行尾注释（`// 弱引用持有：…`）可以改。

- [ ] **Step 2: deep-dive 与规范**

`docs/deep-dive/listener-lifecycle.md`：

- 文件标题改为 `# 监听器生命周期：强引用组件表与弱引用进程级注册表`。
- 顶部那段「状态说明（2026-12-07）」改为：「**现行规则（2026-12-07 修订）**：组件级事件用 `ListenerList`（强引用），只有 `ThemeManager`、`AstMessages` 两个进程级注册表用 `WeakListenerList`。本文 §1–§3 讲的监听器三种死法与容器设计仍然适用；§4.1 描述的『组件级也走弱引用』是 2026-11-08 A5 的做法，已被决策日志 D27 取代，保留作历史。」
- §4.1「消费方显影：弱引用的代价」改为「4.1 两类注册表的分工」：组件级用 `ListenerList`，匿名 lambda 直接传入；进程级用 `WeakListenerList`，调用方若需要回调一定发生要自己保持引用（演示页的 `LOCALE_REBUILD` 是例子）。
- §4.2 第 1 条里的「弱引用纪律与全局监听同一口径」改为「组件级事件用 `ListenerList`（强引用、identity 去重、快照迭代）；`add(null)` 抛 IAE，`remove(null)`/`remove(未注册)` 幂等」。删除其中关于「GC 哨兵自检钉」的那句，换成「判别力有钉：`ListenerListTest` 断言匿名监听器在 GC 之后仍然存活」。
- §6 不变式清单里关于弱引用的行改成描述 `ListenerList`（强引用、add 幂等、快照即拷贝），并注明 `WeakListenerList` 只用于进程级注册表。

`docs/deep-dive/README.md` 第 17 行的条目描述同步修改。

规范 `component-design-guidelines.md` §8：

- 标题 `## 8. 监听器注册规范（2026-12-07 修订，取代 2026-11-08 的 A5 规则；迁移中）` 改为 `## 8. 监听器注册规范（2026-12-07 修订，取代 2026-11-08 的 A5 规则）`。
- 删除 §8.6「迁移中」整节（从 `### 8.6 迁移中` 到它的段落结束，连同它前面的空行）。
- §8.1「传 null」那一条之后加一条：

  > - **存量注册口保持各自的 null 口径**（2026-12-07 之前已有的注册口）：文档写「null 忽略」的继续忽略，写「抛 `IllegalArgumentException`」的继续抛。上一条只约束新增注册口。

- [ ] **Step 3: 决策日志与 CHANGELOG**

`docs/decision-log.md` 的 D27 末尾追加：

```markdown
**D27 裁定 1 的落地记录（2026-12-07）**：新增 `org.swelement.core.ListenerList`（强引用，方法集与 `WeakListenerList` 相同），65 处组件级注册点（49 个文件）迁移过去，广播代码不动；`WeakListenerList` 只剩 `ThemeManager`、`AstMessages` 两处。依赖「GC 后不再回调」的自检（`AstInputNumber`、`AstCarousel`、`AstChart`）反转为「GC 后仍然回调」，前置用 `SelfCheckBase.forceGc()` 证明 GC 确已发生。连带删除 `AstFilterBar` 里为绕开弱引用而设的强持字段，以及演示页里的同类写法。

两点补充裁定：

1. **存量注册口的 null 口径不变。** 各口现在并不统一：`AstTable` 的行点击口是 `add(null)` 抛 `IllegalArgumentException`，`AstUpload`、`AstForm` 等的 javadoc 写的是「null 忽略」，自检也有钉。这次只换容器，不改任何口的入参行为，所以 `ListenerList.add(null)` 忽略 null。§8.1 的「`add(null)` 抛 IAE」只约束新增注册口。存量广播循环里已有的逐监听器异常隔离（如 `AstForm.fireFieldChange`）同样不动，它与 §8.1「不逐个捕获」的差异登记为存量，改到那段代码时再统一。
2. **`AstForm` 摘除字段时注销适配器。** `AstForm` 的输入组件是调用方传入的，字段摘除后调用方往往还持有它。弱引用时适配器靠 GC 清出，改强引用后会一直挂着，已摘除的字段继续触发值变更回调。所以字段行改为登记注销动作，`removeField`、`clearFields` 时执行，由 `AstFormFieldChangeTest` 钉住。
```

`CHANGELOG.md` 在 `## [未发布]` 下第一条位置插入：

```markdown
- **行为变更 · refactor(core,ui,composite): 组件级监听器改为强引用（决策日志 D27）**——新增
  `ListenerList`（强引用，API 与 `WeakListenerList` 相同），65 处注册点迁移；弱引用只保留给
  `ThemeManager`、`AstMessages` 两个进程级注册表。效果：`addXxxListener(x -> …)` 这类匿名回调
  不再被垃圾回收静默吞掉。使用方的义务：短命对象监听长命组件时，在销毁时调用 `remove`。
  连带：`AstPagination.addPageChangeListener(null)` 由「翻页时才抛 NPE」改为注册时抛
  `IllegalArgumentException`；`AstForm.removeField`、`clearFields` 摘除字段时注销其值变更适配器，
  摘除后改输入组件的值不再触发该字段的回调；新增 JUnit 检查 `ListenerListTest`、`AstFormFieldChangeTest`。
```

- [ ] **Step 4: 文档门禁**

```bash
python tools/quick-checks.py 2>&1 | tail -12
```

`.md` 改动会触发 `DocSnippetCheck` 和 `SampleCodeCheck`。预期通过；如果 `DocSnippetCheck` 报某篇文档的示例编译失败，说明改动碰到了代码块里的语句，修回去。

- [ ] **Step 5: 全量门禁**

```bash
python tools/run-checks.py 2>&1 | tail -6
python tools/run-checks.py --junit 2>&1 | tail -3
```

全量门禁约 9 分钟，后台运行。预期分别是 `ALL N CHECKS PASSED` 和 JUnit 的 `OK (N tests)`。

- [ ] **Step 6: 提交**

门禁通过后分两次提交。第一次是代码：

```bash
git add src/org/swelement/core/ListenerList.java test/java/org/swelement/core/ListenerListTest.java run-tests.bat src
git commit -F- <<'EOF'
refactor(core,ui,composite): 组件级监听器改为强引用——新增 ListenerList（API 与 WeakListenerList 相同），
65 处注册点迁移，弱引用只留 ThemeManager 与 AstMessages 两个进程级注册表；依赖「GC 后不再回调」的
自检反转为「GC 后仍然回调」（SelfCheckBase.forceGc 作前置）；删除 AstFilterBar、AstForm 与演示页里
为绕开弱引用而设的强持写法；AstPagination.addPageChangeListener(null) 改为注册时抛 IAE
EOF
```

第二次是文档：

```bash
git add docs
git commit -m "docs(listeners): 组件文档、API 文档、教程与 deep-dive 对齐监听器强引用规则，规范 §8 转为生效，决策日志 D27 落地记录"
```

提交后执行 `git status --short`，预期为空（`tmp-scratch/` 已被忽略）。不要推送。

---

## 自检记录

- 规格覆盖：设计文档 §5「批次一 · 2」的范围——新增 `ListenerList`（任务 1）、约 65 处注册点改声明类型且广播循环不动（任务 2）、弱引用只留两个进程级注册表（任务 2 的保留清单）、改写自检里的 GC 钉（任务 3）、删除 javadoc 里的弱引用提示（任务 4）、更新 `listener-lifecycle.md` 和教程（任务 6）。设计里提到的 `AstFilterBar` 强持字段在任务 4 删除。
- 规格之外的两处补充：`AstForm` 摘除字段时注销适配器（强引用带来的必要性，规格没预料到），存量注册口 null 口径的澄清（规范与存量代码不一致）。两处都记入决策日志。
- 不在本计划内：把 `ArrayList`、`EventListenerList` 保存监听器的组件统一迁到 `ListenerList`。它们本来就是强引用，不构成本次要修的缺陷，留给「触碰即改」。
