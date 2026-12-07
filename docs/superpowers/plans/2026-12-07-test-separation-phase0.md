# 测试分离第 0 期 实施计划（批次一 · 子项目 3）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 去掉运行期路径上改变行为的 `assert`，给开发期检查加统一开关，加一个不依赖字体栅格的冒烟检查，铺好「新增检查走 JUnit」的通道，并把分层检查推广到全部包。

**Architecture:** 开发期检查收敛到 `ElementTheme` 的一个开关（默认跟随 `-ea`，`-Dswing.element.checks=false` 关闭）。必须生效的检查改成显式异常。三个静态门禁工具（运行期 assert、文案键、包依赖方向）和它们共用的源码扫描器放在 `tools/` 默认包；冒烟检查放在 `org.swelement.agent`（复用那里包私有的反射工厂和布局工具）。

**Tech Stack:** Java 8、JUnit 4、Windows 批处理、Python 3。

**Spec:** `docs/superpowers/specs/2026-12-07-standards-revision-and-remediation-design.md` §3.5、§5「批次一 · 3」；规范 `docs/superpowers/specs/component-design-guidelines.md` §2.1、§12、§14.2。

**执行顺序:** 在「监听器改强引用」「发布与 CI」两份计划之后执行。本计划用到它们产出的 `tools/gate-renumber.py`、`tools/jdk8.bat`、门禁里的 `VersionCheck` 块和重写后的 `.github/workflows/ci.yml`。

## Global Constraints

- JDK 8 是基准工具链。迭代用 `python tools/quick-checks.py`；提交前必须跑全量门禁 `python tools/run-checks.py`（后台运行，看输出最后一行 `ALL N CHECKS PASSED`）。
- **不按任务单独提交。** 由最后的任务统一跑门禁、统一提交。
- Java 源文件和多数 Markdown 是 CRLF；`.bat` 必须 CRLF、纯 ASCII。改动一律用 Python 按字节读写，保持原换行符。
- Shell 里用 `python`，不要用 `python3`。打印中文用 `sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')`。
- 不要结束任何不是自己启动的 Java 进程，尤其不要碰 `org.swelement.mcp.McpServer`。
- 新增检查写成 JUnit，放 `test/java/org/swelement/<包>/`，类名 `<类名>Test`，用 `org.junit.Assert` 断言（JUnit 入口不带 `-ea`）。已有的 `selfCheck` 只能改已有断言，不能加新检查。
- **产品代码不得出现 `assert`**（规范 §12.1）：必须生效的检查用显式异常；开发期检查用 `ElementTheme.check`。
- 文档和注释里不要写死门禁项数、组件数、测试数，写「以清单或脚本输出为准」。
- 提交格式 `<type>(<scope>): 中文描述`，在 main 上提交，不推送。
- 新增 `run-checks.bat` 检查项之后运行 `python tools/gate-renumber.py` 重排编号；新块的编号先随便照抄邻项。

## 背景事实（实现时不要偏离）

- 运行期路径上的 `assert`（第一个 `selfCheck(`/`main(` 之前，或内部类里）：`AnimatedPopup.java:573`（`setVisible(true)`）、`AstMessages.java:3478`（缺键）、`AstQrCode.java:520`（`placeData` 布码不变量）、`AstTreeSelect.java:1196`（`searchEditor != null`）；「白字豁免」等值钉 9 处：`AstCalendar.java:558`、`AstDatePicker.java:1458/1667/1905`、`AstCascader.java:954/1309/1344`、`PrintUtil.java:1726-1727`。另有 3 处只被自检调用但命名不符约定的：`AstSlider.fireKey`（651–658）、`AstTree.fireTreeKey`（1692–1698）。
- `ElementTheme.assertContrast`（431–437）是全部对比度断言的唯一实现；`SelfCheckBase` 与 `AstAbstractComponent` 里是单行委托。运行期路径上的调用约 120 处，不用逐处改。
- 全 `src/` 没有任何一处对弹层本身调 `setVisible(true)`，也没有类继承 `AnimatedPopup`。外部只有 `setVisible(false)`。
- `AstMessages.get` 的 javadoc 写「永不抛」，745 处调用里 725 处第一个实参是字符串字面量，8 处是两支都为字面量的三元，12 处是变量。全库没有对 `AstMessages` 的静态 import。
- `ElementTheme` 同包的 `Animator` 已经用 `swelement.animation` 作属性名；规范写定的检查开关名是 `swing.element.checks`。
- `UiRenderTool`（`src/org/swelement/agent/`，`public final class`）的 `static JComponent instantiate(Class<?>) throws Exception`（238 行）、`static void deepLayout(JComponent, int, int)`（356 行）、`static String classifyRenderError(Throwable)`（112–117 行，根因是 `HeadlessException` 时返回 `HEADLESS_UNSUPPORTED`）都是包私有静态方法。
- `ThemeManager`：`public static Theme getCurrent()`、`setCurrent(String themeName)`、`List<String> getAvailableThemes()`；`Theme.getName()`。`AstMessages.getLocale()`、`setLocale(Locale)`。
- `docs/generated/components.json` 顶层 `components` 数组，每条有 `fqcn`。
- 包依赖方向的产品代码违规（注释和字符串不算）只有规范 §2.1 已登记的五类，外加一处漏登的：`framework/AstAbstractComponent.java:63` 静态初始化调用 `org.swelement.ui.AstScrollBarUI.installGlobally()`。`core/theme/Density.java:95` 和 chart 包三个文件对上层的提及都在自检代码里。
- `tools/CompositeBoundaryCheck.java`（159 行）现在的三条检查：基础四包零 `import org.swelement.composite`、composite 包类名后缀词表、composite 包零 `setAccessible(`。门禁位置：编译在 666–667 行，运行在 677–678 行。
- `docs/offline.html` 由 `python docs/generate-offline.py` 生成，文档改动后要重新生成。
- 现有 JUnit 测试全部是数据层，没有字体度量、像素断言或真实窗口。

## 文件结构

| 文件 | 职责 | 任务 |
|---|---|---|
| `tools/SourceScan.java`（新） | 去注释、去字符串，保留行结构；三个静态门禁共用 | 1 |
| `tools/RuntimeAssertCheck.java`（新） | 产品代码零 `assert` | 1 |
| `src/org/swelement/core/ElementTheme.java` | 检查开关、`check`、`assertContrast` 改写 | 1 |
| `src/org/swelement/core/AnimatedPopup.java`、`test/java/org/swelement/core/AnimatedPopupTest.java`（新） | `setVisible(true)` 抛异常 | 2 |
| `src/org/swelement/framework/util/AstMessages.java`、`tools/I18nKeyCheck.java`（新）、`test/java/org/swelement/framework/util/AstMessagesTest.java`（新） | 缺键告警与静态查键 | 3 |
| `src/org/swelement/agent/SmokeCheck.java`（新） | 离屏冒烟 | 4 |
| `run-tests.bat`、`tools/quick-checks.py` | JUnit 自动发现与快检映射 | 5 |
| `tools/LayerBoundaryCheck.java`（由 `CompositeBoundaryCheck.java` 改名重写） | 全包依赖方向 | 6 |
| `.github/workflows/ci.yml`、规范、决策日志、CHANGELOG | CI 冒烟、文档对齐、门禁、提交 | 7 |

---

### Task 1: 开发期检查开关，运行期 `assert` 清零

**Files:**
- Create: `tools/SourceScan.java`、`tools/RuntimeAssertCheck.java`
- Modify: `src/org/swelement/core/ElementTheme.java:416-437`
- Modify: `AstCalendar.java:558`、`AstDatePicker.java:1458/1667/1905`、`AstCascader.java:954/1309/1344`、`framework/util/PrintUtil.java:1726-1727`、`ui/AstQrCode.java:520`、`ui/AstTreeSelect.java:1196`、`ui/AstSlider.java:651-658`、`ui/AstTree.java:1692-1698`
- Modify: `run-checks.bat`（新增一个检查块）

- [ ] **Step 1: 写共用扫描器 `tools/SourceScan.java`**

```java
import java.util.ArrayList;
import java.util.List;

/** 源码扫描的共用工具：去掉注释（可选去掉字符串字面量），保留行数与行内位置。default 包，仅供 tools/ 下的门禁使用。 */
final class SourceScan {

    private SourceScan() { }

    /**
     * 逐行去注释；{@code keepStrings} 为 false 时把字符串和字符字面量换成空串。
     * 被去掉的注释换成一个空格，避免两侧的标记粘连成一个。
     */
    static List<String> strip(List<String> lines, boolean keepStrings) {
        List<String> out = new ArrayList<String>(lines.size());
        boolean inBlock = false;
        for (String line : lines) {
            StringBuilder b = new StringBuilder(line.length());
            int i = 0;
            int n = line.length();
            while (i < n) {
                if (inBlock) {
                    int end = line.indexOf("*/", i);
                    if (end < 0) {
                        i = n;
                    } else {
                        inBlock = false;
                        i = end + 2;
                    }
                    continue;
                }
                if (line.startsWith("/*", i)) {
                    inBlock = true;
                    b.append(' ');
                    i += 2;
                    continue;
                }
                if (line.startsWith("//", i)) break;
                char c = line.charAt(i);
                if (c == '"' || c == '\'') {
                    int start = i;
                    i++;
                    while (i < n && line.charAt(i) != c) {
                        if (line.charAt(i) == '\\') i++;
                        i++;
                    }
                    i++;
                    if (keepStrings) {
                        b.append(line, start, i);
                    } else {
                        b.append(c == '"' ? "\"\"" : "''");
                    }
                    continue;
                }
                b.append(c);
                i++;
            }
            out.add(b.toString());
        }
        return out;
    }
}
```

- [ ] **Step 2: 先写 `RuntimeAssertCheck`，看它抓出已知的那些**

`tools/RuntimeAssertCheck.java`：

```java
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 运行期 assert 门禁（开发规范 §12.1：产品代码不得有改变行为的 assert）。
 *
 * <p>扫描 src/org/swelement 下（demo、agent 包不进产品 jar，跳过）的每个 .java：
 * 第一个 {@code void selfCheck(} 或 {@code void main(} 之前的代码是产品代码，其中不得出现 assert。
 * 唯一例外是以 assert 开头命名的测试辅助方法（如 {@code assertKeyboardAccessible}），它们只在自检里被调用。</p>
 *
 * <p>已知盲区：自检方法之后才定义的内部类不在扫描范围内，靠评审把关。</p>
 *
 * <p>用法：java -cp out RuntimeAssertCheck [项目根目录]。退出码：0 通过；1 存在违规；2 环境错误。</p>
 */
public class RuntimeAssertCheck {

    /** 产品代码与测试代码的分界：第一个 selfCheck 或 main 的声明行。 */
    private static final Pattern TEST_ENTRY = Pattern.compile("\\bvoid\\s+(selfCheck|main)\\s*\\(");

    /** 方法声明（近似）：带访问或 static/final/synchronized/abstract 修饰的「方法名(…」。 */
    private static final Pattern METHOD = Pattern.compile(
            "^\\s*(?:(?:public|protected|private|static|final|synchronized|abstract)\\s+)+"
            + "[\\w.<>\\[\\],?\\s]+?\\s+(\\w+)\\s*\\([^;]*$");

    /** METHOD 可能误认成声明的控制关键字。 */
    private static final Pattern CONTROL = Pattern.compile(
            "if|for|while|switch|catch|return|new|else|try|do|synchronized|throw");

    private static final Pattern ASSERT = Pattern.compile("\\bassert\\b");

    public static void main(String[] args) throws IOException {
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        final Path src = root.resolve("src").resolve("org").resolve("swelement");
        if (!Files.isDirectory(src)) {
            System.err.println("ERROR: 未找到 src/org/swelement 目录（请在项目根目录运行）");
            System.exit(2);
        }
        final List<Path> files = new ArrayList<Path>();
        Files.walkFileTree(src, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                return dir.endsWith("demo") || dir.endsWith("agent")
                        ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(".java")) files.add(file);
                return FileVisitResult.CONTINUE;
            }
        });

        int violations = 0;
        for (Path f : files) {
            List<String> lines = SourceScan.strip(Files.readAllLines(f, StandardCharsets.UTF_8), false);
            int cut = lines.size();
            for (int i = 0; i < lines.size(); i++) {
                if (TEST_ENTRY.matcher(lines.get(i)).find()) {
                    cut = i;
                    break;
                }
            }
            String method = "";
            for (int i = 0; i < cut; i++) {
                String line = lines.get(i);
                Matcher mm = METHOD.matcher(line);
                if (mm.find() && !CONTROL.matcher(mm.group(1)).matches()) method = mm.group(1);
                if (ASSERT.matcher(line).find() && !method.startsWith("assert")) {
                    violations++;
                    System.err.println("FAIL " + src.relativize(f) + ":" + (i + 1)
                            + " 产品代码不得有 assert（开发规范 §12.1）：必须生效的检查用显式异常，"
                            + "开发期检查用 ElementTheme.check，测试辅助方法以 assert 开头命名: " + line.trim());
                }
            }
        }

        if (violations > 0) {
            System.err.println("RuntimeAssertCheck: FAILED, " + violations + " 处违规");
            System.exit(1);
        }
        System.out.println("RuntimeAssertCheck OK");
    }
}
```

```bash
cd "/d/Program Files/code/swing-element-ui"
J="/c/Program Files/Java/jdk1.8.0_311/bin"
"$J/javac" -encoding UTF-8 -d out tools/SourceScan.java tools/RuntimeAssertCheck.java
"$J/java" -cp out RuntimeAssertCheck .
```

预期（这是它的 RED）：报出的每一处都在「背景事实」列出的位置上——`AnimatedPopup:573`、`AstMessages:3478`、`AstCalendar:558`、`AstDatePicker` 三处、`AstCascader` 三处、`AstQrCode:520`、`AstTreeSelect:1196`，以及 `AstSlider`、`AstTree` 的两个自检辅助方法里的。出现清单之外的位置就停下来核对：它是真漏了，还是 METHOD 正则把某个方法名认错了。

- [ ] **Step 3: `ElementTheme` 加开关和 `check`，改写 `assertContrast`**

把 431–437 行的四参 `assertContrast` 换成下面三段（放在原位置；它上方 javadoc 里关于「非 -ea 下零计算」的句子改成「检查开关关闭时零计算」）：

```java
    /**
     * 开发期检查开关（开发规范 §12.1）。默认跟随 -ea；{@code -Dswing.element.checks=false}
     * 在自身需要开 -ea 的应用里强制关闭绘制路径上的检查。类加载后不再变化。
     */
    private static final boolean CHECKS = ElementTheme.class.desiredAssertionStatus()
            && !"false".equals(System.getProperty("swing.element.checks"));

    /** 开发期检查当前是否生效（默认跟随 -ea，见 CHECKS 的说明）。 */
    public static boolean checksEnabled() {
        return CHECKS;
    }

    /**
     * 开发期检查：检查开关打开且条件不成立时抛 {@link AssertionError}，否则什么也不做。
     * 用于绘制路径里守卫规则的断言（例如实心填充必须用类型色原色）。不用 assert 关键字，
     * 由 {@code swing.element.checks} 开关统一控制。条件表达式总会求值，只放廉价的条件。
     *
     * @param ok   条件
     * @param what 失败时的说明
     */
    public static void check(boolean ok, String what) {
        if (CHECKS && !ok) throw new AssertionError("[CHECK FAIL] " + what);
    }

    /**
     * 对比度检查（检查开关打开时生效）。失败抛 {@link AssertionError}，消息以 {@code [CONTRAST FAIL }
     * 开头——门禁工具按这个前缀识别，不要改。
     *
     * @param fg       前景色
     * @param bg       背景色
     * @param where    位置描述
     * @param minRatio 最小对比度
     */
    public static void assertContrast(Color fg, Color bg, String where, float minRatio) {
        if (!CHECKS) return;
        float ratio = contrastRatio(fg, bg);
        if (ratio < minRatio) {
            throw new AssertionError("[CONTRAST FAIL " + where + "] ratio=" + String.format("%.2f", ratio)
                    + " (need >= " + String.format("%.2f", minRatio) + ")"
                    + " fg=RGB(" + fg.getRed() + "," + fg.getGreen() + "," + fg.getBlue() + ")"
                    + " bg=RGB(" + bg.getRed() + "," + bg.getGreen() + "," + bg.getBlue() + ")");
        }
    }
```

原有的两个 javadoc（双参重载、四参重载）里其余描述保持不变。

- [ ] **Step 4: 把 11 处等值钉改成 `ElementTheme.check`**

对「背景事实」里那 9 处白字豁免等值钉和 `PrintUtil` 的两处：每一行 `assert COND : MSG;` 改成 `org.swelement.core.ElementTheme.check(COND, MSG);`，条件与消息原样照搬（文件里已经 import 了 `ElementTheme` 的就直接写 `ElementTheme.check`）。不改任何条件。

- [ ] **Step 5: 两处必须生效的检查改成显式异常**

`AstQrCode.java` 第 520 行：

```java
        int expected = size * size - countReserved(reserved);
        if (bitIdx != expected) {
            // 算法不变量：布码必须恰好覆盖非保留区，否则生成的二维码是坏的。必须生效，不靠 -ea。
            throw new IllegalStateException("QR 布码未恰好覆盖非保留区, got " + bitIdx + " expected " + expected);
        }
```

`AstTreeSelect.java` 第 1196 行（原来下一行在 null 时本来就会抛 NullPointerException，这里只是把消息说明白）：

```java
            if (searchEditor == null) {
                throw new IllegalStateException("AstInput 内未找到文本组件");
            }
```

- [ ] **Step 6: 两个自检辅助方法改成 `assert` 开头的名字**

`AstSlider.fireKey` 改名为 `assertKeyBindingThenFire`（声明和全部调用处）；`AstTree.fireTreeKey` 同样改成 `assertKeyBindingThenFire`。方法体不动。

- [ ] **Step 7: 挂进门禁并验证**

在 `run-checks.bat` 的 `VersionCheck` 块（`set /a TOTAL+=1`）之后插入，然后运行 `python tools/gate-renumber.py`：

```bat
echo Compiling SourceScan + RuntimeAssertCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\SourceScan.java tools\RuntimeAssertCheck.java >nul 2>nul
echo [94/224] Checking runtime asserts (RuntimeAssertCheck)...
"%JRUN%" -cp out RuntimeAssertCheck . || set /a FAILED+=1
set /a TOTAL+=1
```

此时它应当仍然报出 `AnimatedPopup:573` 和 `AstMessages:3478` 两处（任务 2、3 处理）。

```bash
python tools/quick-checks.py > tmp-scratch/quick-c1.log 2>&1; tail -15 tmp-scratch/quick-c1.log
"$J/java" -ea -cp out org.swelement.core.SelfCheckBase
```

预期：快检通过（变更类自身的自检）；第二条打印 `SelfCheckBase self-check OK`（默认跟随 `-ea`，检查照常生效）。

再用一个一次性探针验证开关的三种组合。`tmp-scratch/probe/Probe.java`（不入库）：

```java
public class Probe {
    public static void main(String[] a) {
        System.out.print("checksEnabled=" + org.swelement.core.ElementTheme.checksEnabled() + " -> ");
        try {
            org.swelement.core.ElementTheme.assertContrast(java.awt.Color.WHITE, java.awt.Color.WHITE, "probe");
            System.out.println("no throw");
        } catch (AssertionError e) {
            System.out.println("thrown: " + e.getMessage());
        }
    }
}
```

```bash
"$J/javac" -encoding UTF-8 -d tmp-scratch/probe tmp-scratch/probe/Probe.java
"$J/java" -ea -cp "out;tmp-scratch/probe" Probe
"$J/java" -ea -Dswing.element.checks=false -cp "out;tmp-scratch/probe" Probe
"$J/java" -cp "out;tmp-scratch/probe" Probe
```

预期三行依次是：`checksEnabled=true -> thrown: [CONTRAST FAIL probe] ratio=1.00 …`、`checksEnabled=false -> no throw`、`checksEnabled=false -> no throw`。第一行和改之前的行为一致，后两行证明开关生效。把这三行记进报告。

---

### Task 2: `AnimatedPopup.setVisible(true)` 改为抛异常

**Files:**
- Create: `test/java/org/swelement/core/AnimatedPopupTest.java`
- Modify: `src/org/swelement/core/AnimatedPopup.java:563-574`

**Interfaces:**
- Produces: `setVisible(true)` 无条件抛 `UnsupportedOperationException`；`setVisible(false)` 行为不变。

- [ ] **Step 1: 先写测试**

```java
package org.swelement.core;

import org.junit.Test;

/** AnimatedPopup 可见性入口的 JUnit 检查（开发规范 §12.1）。 */
public class AnimatedPopupTest {

    @Test(expected = UnsupportedOperationException.class)
    public void setVisibleTrueIsRejected() {
        new AnimatedPopup().setVisible(true);   // 弹层显示需要锚点，只能走 show(...)
    }

    @Test
    public void hidingANeverShownPopupIsHarmless() {
        new AnimatedPopup().setVisible(false);
    }
}
```

```bash
J="/c/Program Files/Java/jdk1.8.0_311/bin"
"$J/javac" -encoding UTF-8 -cp "out;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" -d out-test test/java/org/swelement/core/AnimatedPopupTest.java
"$J/java" -cp "out;out-test;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" org.junit.runner.JUnitCore org.swelement.core.AnimatedPopupTest 2>&1 | tail -8
```

预期 RED：`setVisibleTrueIsRejected` 失败（`Expected exception: java.lang.UnsupportedOperationException`）。另一个用例如果失败，说明对未显示的弹层调 `setVisible(false)` 会抛异常——停下来报告，不要改测试去迁就。

- [ ] **Step 2: 实现**

把 563–574 行换成：

```java
    /**
     * 可见性入口路由：false → hidePopup()（含淡出）；true 抛 {@link UnsupportedOperationException}——
     * 弹层显示需要锚点与定位参数，请使用 {@code show(invoker, x, y)} / {@code show(invoker, dir)}。
     */
    @Override
    public void setVisible(boolean v) {
        if (!v) { hidePopup(); return; }
        throw new UnsupportedOperationException(
                "AnimatedPopup.setVisible(true) 不受支持——弹层显示需要锚点与定位参数，请使用 show(...)");
    }
```

- [ ] **Step 3: 验证**

重跑 Step 1 的两条命令，预期 `OK (2 tests)`。再跑：

```bash
"$J/java" -ea -cp out org.swelement.core.AnimatedPopup | tail -1
"$J/java" -cp out RuntimeAssertCheck .
```

预期：自检通过；`RuntimeAssertCheck` 此时只报 `AstMessages:3478` 一处。

---

### Task 3: 缺键告警与文案键的静态门禁

**Files:**
- Create: `tools/I18nKeyCheck.java`、`test/java/org/swelement/framework/util/AstMessagesTest.java`
- Modify: `src/org/swelement/framework/util/AstMessages.java:3473-3479`（及新增一个静态字段和一个私有方法）
- Modify: `run-checks.bat`（新增一个检查块）

- [ ] **Step 1: 先写测试，在 `-ea` 下看它失败**

`test/java/org/swelement/framework/util/AstMessagesTest.java`：

```java
package org.swelement.framework.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** AstMessages 取文案回落的 JUnit 检查（开发规范 §12.1）。 */
public class AstMessagesTest {

    @Test
    public void missingKeyFallsBackToTheKeyItself() {
        // javadoc 约定「永不抛」：开不开 -ea 都一样，缺键只回落
        assertEquals("zz.no-such-key", AstMessages.get("zz.no-such-key"));
    }
}
```

```bash
J="/c/Program Files/Java/jdk1.8.0_311/bin"
"$J/javac" -encoding UTF-8 -cp "out;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" -d out-test test/java/org/swelement/framework/util/AstMessagesTest.java
"$J/java" -ea -cp "out;out-test;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" org.junit.runner.JUnitCore org.swelement.framework.util.AstMessagesTest 2>&1 | tail -6
```

预期 RED：`AssertionError`，消息 `i18n 键在三包与 DEFAULTS 中均缺失: zz.no-such-key`。（不带 `-ea` 时它现在就能过，所以 RED 必须在 `-ea` 下看。）

- [ ] **Step 2: 实现**

把 3473–3479 行换成：

```java
                // 三级回落终点 → 第四级：代码内嵌中文默认表（裸键防线——运行环境
                // classpath 上的 properties 过期/缺失时界面仍显示正确中文）。
                String fb = DEFAULTS.get(key);
                if (fb != null) return fb;
                // 四级回落终点：返回键名并告警一次。不用 assert（开发规范 §12.1）——
                // -da 下静默、-ea 下抛错，行为随启动参数变，也违背本方法「永不抛」的约定。
                // 键名笔误由门禁的 I18nKeyCheck 静态发现。
                warnMissingKey(key);
                return key;
```

在 `bundle` 这个静态字段附近加：

```java
    /** 已告警过的缺失文案键（每键每进程告警一次，防刷屏）。 */
    private static final java.util.Set<String> MISSING_WARNED =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    /** 缺失文案键告警。直写 System.err 是过渡做法，整改批次二迁到 AstLog。 */
    private static void warnMissingKey(String key) {
        if (MISSING_WARNED.add(key)) {
            System.err.println("[AstMessages] 缺少文案键，界面显示键名: " + key);
        }
    }
```

重跑 Step 1 的第二条命令，预期 `OK (1 test)`，stderr 有一行 `[AstMessages] 缺少文案键，界面显示键名: zz.no-such-key`。再跑 `"$J/java" -cp out RuntimeAssertCheck .`，预期 `RuntimeAssertCheck OK`。

- [ ] **Step 3: 写 `tools/I18nKeyCheck.java`**

```java
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文案键门禁：源码里直接写在 {@code AstMessages.get("…")} / {@code getFmt("…")} 实参上的键
 * 必须在 messages.properties 里有定义。
 *
 * <p>三元表达式两支的字面量都查；用加号拼接的不查；实参是变量或数组元素的查不到——这类键
 * 由各组件自检里的文案断言覆盖。三个语言包之间的键集一致性由 AstMessages 的自检把关。</p>
 *
 * <p>用法：java -cp out I18nKeyCheck [项目根目录]；{@code --selftest} 只跑内置用例。
 * 退出码：0 通过；1 有缺失键；2 环境错误。</p>
 */
public class I18nKeyCheck {

    private static final Pattern CALL = Pattern.compile("\\bAstMessages\\s*\\.\\s*(get|getFmt)\\s*\\(");
    private static final Pattern LITERAL = Pattern.compile("\"([^\"\r\n]*)\"");

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && "--selftest".equals(args[0])) {
            selftest();
            return;
        }
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path props = root.resolve("src/org/swelement/resources/messages.properties");
        if (!Files.isRegularFile(props)) {
            System.err.println("ERROR: 未找到 " + props + "（请在项目根目录运行）");
            System.exit(2);
        }
        Set<String> keys = loadKeys(props);
        final Path src = root.resolve("src").resolve("org").resolve("swelement");
        final List<Path> files = new ArrayList<Path>();
        Files.walkFileTree(src, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(".java")) files.add(file);
                return FileVisitResult.CONTINUE;
            }
        });

        int missing = 0;
        int checked = 0;
        for (Path f : files) {
            List<String> lines = SourceScan.strip(Files.readAllLines(f, StandardCharsets.UTF_8), true);
            String text = String.join("\n", lines);
            Matcher m = CALL.matcher(text);
            while (m.find()) {
                String arg = firstArgument(text, m.end());
                for (String lit : completeLiterals(arg)) {
                    checked++;
                    if (!keys.contains(lit)) {
                        missing++;
                        int line = countChar(text, '\n', m.start()) + 1;
                        System.err.println("FAIL " + src.relativize(f) + ":" + line
                                + " 文案键未在 messages.properties 中定义: " + lit);
                    }
                }
            }
        }
        System.out.println("I18nKeyCheck: 查过 " + checked + " 处字面量键");
        if (missing > 0) {
            System.err.println("I18nKeyCheck: FAILED, " + missing + " 处缺失");
            System.exit(1);
        }
        System.out.println("I18nKeyCheck OK");
    }

    /** 从 from 起取第一个实参的文本：到深度为 0 的逗号或右括号为止（可跨行）。 */
    static String firstArgument(String text, int from) {
        int depth = 0;
        int i = from;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '"') {
                i++;
                while (i < text.length() && text.charAt(i) != '"') {
                    if (text.charAt(i) == '\\') i++;
                    i++;
                }
            } else if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' && depth == 0) {
                break;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            } else if (c == ',' && depth == 0) {
                break;
            }
            i++;
        }
        return text.substring(from, Math.min(i, text.length()));
    }

    /**
     * 实参里「完整充当键」的字面量：后面（跳过空白）紧跟右括号、逗号、问号或冒号。
     * 后面是加号的属于拼接前缀，不算键。
     */
    static List<String> completeLiterals(String arg) {
        List<String> out = new ArrayList<String>();
        Matcher m = LITERAL.matcher(arg);
        while (m.find()) {
            int after = m.end();
            while (after < arg.length() && Character.isWhitespace(arg.charAt(after))) after++;
            if (after >= arg.length() || "),?:".indexOf(arg.charAt(after)) >= 0) {
                out.add(m.group(1));
            }
        }
        return out;
    }

    private static Set<String> loadKeys(Path props) throws IOException {
        Set<String> keys = new LinkedHashSet<String>();
        for (String line : Files.readAllLines(props, StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#") || t.startsWith("!")) continue;
            int eq = indexOfUnescaped(t);
            if (eq > 0) keys.add(t.substring(0, eq).trim());
        }
        return keys;
    }

    /** 键与值的分界：第一个没被反斜杠转义的 = 或 :。 */
    private static int indexOfUnescaped(String t) {
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if ((c == '=' || c == ':') && (i == 0 || t.charAt(i - 1) != '\\')) return i;
        }
        return -1;
    }

    private static int countChar(String s, char c, int upto) {
        int n = 0;
        for (int i = 0; i < upto && i < s.length(); i++) {
            if (s.charAt(i) == c) n++;
        }
        return n;
    }

    /** 内置用例：三元、拼接前缀、跨行调用、getFmt。失败时退出码 1。 */
    private static void selftest() {
        String text = String.join("\n",
                "String a = AstMessages.get(cond ? \"x.yes\" : \"x.no\");",
                "String b = AstMessages.get(\"prefix.\" + suffix, 1);",
                "String c = AstMessages.getFmt(",
                "        \"fmt.key\", arg);",
                "String d = AstMessages.get(\"plain.key\");");
        List<String> found = new ArrayList<String>();
        Matcher m = CALL.matcher(text);
        while (m.find()) {
            found.addAll(completeLiterals(firstArgument(text, m.end())));
        }
        List<String> expected = new ArrayList<String>(
                java.util.Arrays.asList("x.yes", "x.no", "fmt.key", "plain.key"));
        if (!found.equals(expected)) {
            System.err.println("I18nKeyCheck selftest FAILED: got " + found + ", want " + expected);
            System.exit(1);
        }
        System.out.println("I18nKeyCheck selftest OK");
    }
}
```

- [ ] **Step 4: 跑自测和真实扫描**

```bash
"$J/javac" -encoding UTF-8 -d out tools/SourceScan.java tools/I18nKeyCheck.java
"$J/java" -cp out I18nKeyCheck --selftest
"$J/java" -cp out I18nKeyCheck .
```

预期：自测通过。真实扫描如果报缺失键，逐个看：是真的漏了文案（补到三个语言包和 `DEFAULTS`，四处同步），还是那个字面量其实不是键（说明扫描规则误判，停下来报告，不要放宽规则去迁就）。

再做一次反向验证：在任一产品源文件里临时加一行 `String zz = AstMessages.get("zz.no-such-key");`，重跑应当报出这个键和那一行，验证完删掉并用 `git diff --stat` 确认没有残留。

- [ ] **Step 5: 挂进门禁**

在 `RuntimeAssertCheck` 块之后插入，编译行改成一次编三个文件，然后运行 `python tools/gate-renumber.py`：

```bat
echo Compiling SourceScan + RuntimeAssertCheck + I18nKeyCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\SourceScan.java tools\RuntimeAssertCheck.java tools\I18nKeyCheck.java >nul 2>nul
echo [95/224] Checking i18n keys (I18nKeyCheck)...
"%JRUN%" -cp out I18nKeyCheck . || set /a FAILED+=1
set /a TOTAL+=1
```

（把任务 1 插入的那条 `echo Compiling SourceScan + RuntimeAssertCheck...` 和对应的 javac 行换成上面两行，不要留两份编译行。）

---

### Task 4: 离屏冒烟检查

**Files:**
- Create: `src/org/swelement/agent/SmokeCheck.java`
- Modify: `run-checks.bat`（新增一个检查块）

**Interfaces:**
- Produces: `java -Djava.awt.headless=true -cp out org.swelement.agent.SmokeCheck [项目根目录]`，有失败时退出码 1。它由 `build.bat` 随 `src/` 一起编译，不需要单独的编译行；打包时随 agent 包一起被排除在产品 jar 之外。

- [ ] **Step 1: 写 `SmokeCheck`**

```java
package org.swelement.agent;

import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.HeadlessException;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.swelement.core.Animator;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.util.AstMessages;

/**
 * 离屏冒烟检查（开发规范 §14.2）：把组件目录里的每个组件实例化、布局、绘制一遍，再逐个切到
 * 其它主题、切到英文各绘制一遍。只断言「不抛异常」——不断言像素、不依赖字体栅格，所以能在
 * JDK 8 之外的运行时和无显示环境（{@code -Djava.awt.headless=true}）上运行。
 *
 * <p>三类不算失败：无显示环境下构造不了的（根因是 HeadlessException，计入 headless-unsupported）、
 * 不是 JComponent 的目录条目、{@link #SKIP} 里登记并写明原因的。</p>
 *
 * <p>用法：java -Djava.awt.headless=true -cp out org.swelement.agent.SmokeCheck [项目根目录]。
 * 退出码：0 通过；1 有失败；2 环境错误（组件目录缺失）。</p>
 */
public final class SmokeCheck {

    private static final int W = 360;
    private static final int H = 240;
    private static final Pattern FQCN = Pattern.compile("\"fqcn\"\\s*:\\s*\"([^\"]+)\"");

    /** 不参与冒烟的目录条目：fqcn → 原因。反射工厂合不出合适构造参数、或本身就要真实窗口的组件才登记。 */
    private static final java.util.Map<String, String> SKIP = new java.util.LinkedHashMap<String, String>();

    private SmokeCheck() { }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        List<String> fqcms = catalog(root.resolve("docs/generated/components.json"));
        if (fqcms.isEmpty()) {
            System.err.println("ERROR: docs/generated/components.json 缺失或为空");
            System.exit(2);
        }
        System.out.println("SmokeCheck: java=" + System.getProperty("java.version")
                + ", headless=" + GraphicsEnvironment.isHeadless()
                + ", components=" + fqcms.size());
        boolean animations = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);   // 切主题直接跳到终值
        int ok = 0;
        int headless = 0;
        int notComponent = 0;
        int skipped = 0;
        List<String> failures = new ArrayList<String>();
        try {
            for (String fq : fqcms) {
                if (SKIP.containsKey(fq)) {
                    skipped++;
                    continue;
                }
                String r = runOnEdt(fq);
                if (r == null) {
                    ok++;
                } else if ("HEADLESS_UNSUPPORTED".equals(r)) {
                    headless++;
                } else if ("NOT_A_COMPONENT".equals(r)) {
                    notComponent++;
                } else {
                    failures.add(fq + " -> " + r);
                }
            }
        } finally {
            Animator.setAnimationsEnabled(animations);
        }
        System.out.println("SmokeCheck: ok=" + ok + ", headless-unsupported=" + headless
                + ", not-a-component=" + notComponent + ", skipped=" + skipped
                + ", failed=" + failures.size());
        for (String f : failures) {
            System.err.println("FAIL " + f);
        }
        if (!failures.isEmpty()) System.exit(1);
        System.out.println("SmokeCheck OK");
        System.exit(0);   // 组件可能留下定时器等非守护线程，显式退出
    }

    /** 在 EDT 上对一个目录条目做完整练习；返回 null（通过）或结果类别。 */
    static String runOnEdt(final String fq) {
        final String[] result = new String[1];
        final Throwable[] error = new Throwable[1];
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                @Override public void run() {
                    try {
                        result[0] = exercise(fq);
                    } catch (Throwable t) {
                        error[0] = t;
                    }
                }
            });
        } catch (Exception e) {
            error[0] = e;
        }
        if (error[0] == null) return result[0];
        return "HEADLESS_UNSUPPORTED".equals(UiRenderTool.classifyRenderError(error[0]))
                ? "HEADLESS_UNSUPPORTED" : "FAILED: " + error[0];
    }

    /** 实例化 → 布局 → 绘制；再逐个切到其它主题、切到英文各绘制一遍。返回 null 表示通过。 */
    static String exercise(String fq) throws Exception {
        Class<?> k;
        try {
            k = Class.forName(fq);
        } catch (ClassNotFoundException e) {
            return "CLASS_NOT_FOUND";
        }
        JComponent c = UiRenderTool.instantiate(k);
        if (c == null) return "NOT_A_COMPONENT";
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        UiRenderTool.deepLayout(c, W, H);
        paint(c, img);

        Theme theme = ThemeManager.getCurrent();
        List<String> others = new ArrayList<String>(ThemeManager.getAvailableThemes());
        others.remove(theme.getName());
        Locale locale = AstMessages.getLocale();
        try {
            for (String name : others) {
                ThemeManager.setCurrent(name);
                paint(c, img);
            }
            AstMessages.setLocale(Locale.ENGLISH);
            paint(c, img);
        } finally {
            AstMessages.setLocale(locale);
            ThemeManager.setCurrent(theme.getName());
        }
        return null;
    }

    static void paint(JComponent c, BufferedImage img) {
        Graphics2D g = img.createGraphics();
        try {
            c.paint(g);
        } finally {
            g.dispose();
        }
    }

    static List<String> catalog(Path json) throws Exception {
        List<String> out = new ArrayList<String>();
        if (!Files.isRegularFile(json)) return out;
        Matcher m = FQCN.matcher(new String(Files.readAllBytes(json), StandardCharsets.UTF_8));
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }
}
```

`Animator` 的开关读取方法名如果不一样（看 `Animator.java` 94 行往下的那个方法），按实际的改。

- [ ] **Step 2: 首跑并分诊**

```bash
python tools/quick-checks.py > tmp-scratch/quick-c4.log 2>&1; tail -5 tmp-scratch/quick-c4.log
"$J/java" -Djava.awt.headless=true -cp out org.swelement.agent.SmokeCheck . > tmp-scratch/smoke-8.log 2>&1; echo "exit=$?"; tail -30 tmp-scratch/smoke-8.log
```

对每个 `FAIL` 逐个判断：

- 根因是反射工厂合不出合适的构造参数（工具的限制）：登记进 `SKIP`，原因写清楚。
- 根因是组件自身的缺陷（空指针、状态没初始化、切主题或切语言时抛异常）：这是冒烟检查的收获。修得掉的小问题就修，并在报告里单列；不好修的停下来报告。
- 同一类原因涉及很多条目时，不要逐条登记，先停下来报告。

目标：JDK 8、headless 下 `exit=0`、`SmokeCheck OK`。报告里写明 ok、headless-unsupported、skipped 各是多少，以及每个 `SKIP` 条目的原因。

- [ ] **Step 3: 在新一些的 JDK 上跑一遍**

本机只有 JDK 8 和 JDK 26；11、17、21 交给 CI（任务 7）。用 JDK 26 当「更新的运行时」的代表：

```bash
J26="/c/Program Files/Java/jdk-26.0.2/bin"
rm -rf out26 && mkdir -p out26/org/swelement/resources
find src -name "*.java" > out26/sources.txt
"$J26/javac" --release 8 -encoding UTF-8 -nowarn -d out26 @out26/sources.txt 2>&1 | tail -5
cp src/org/swelement/resources/* out26/org/swelement/resources/
"$J26/java" -Djava.awt.headless=true -cp out26 org.swelement.agent.SmokeCheck . > tmp-scratch/smoke-26.log 2>&1; echo "exit=$?"; tail -8 tmp-scratch/smoke-26.log
"$J26/java" -cp "out26;out-test;lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar" org.junit.runner.JUnitCore org.swelement.core.AnimatedPopupTest org.swelement.framework.util.AstMessagesTest 2>&1 | tail -3
```

预期：编译通过；冒烟 `exit=0`（两个 JDK 的分类计数可以不同——headless 不支持的组件集合可能不一样，把两个都记下来）；两个新 JUnit 测试在 JDK 26 上也通过。`out26/` 已被 git 忽略，留着无妨。

- [ ] **Step 4: 挂进门禁**

在 `I18nKeyCheck` 块之后插入，然后运行 `python tools/gate-renumber.py`：

```bat
echo [96/224] Offscreen smoke check (catalog components, headless)...
"%JRUN%" -Djava.awt.headless=true -cp out org.swelement.agent.SmokeCheck . || set /a FAILED+=1
set /a TOTAL+=1
```

---

### Task 5: JUnit 通道——自动发现与快检映射

**Files:**
- Modify: `run-tests.bat`（整体重写）、`tools/quick-checks.py`

- [ ] **Step 1: `run-tests.bat` 改成自动发现**

此时文件的第 5 行已经是 `call "%~dp0tools\jdk8.bat"`（发布与 CI 计划改的），第 17、24 行是两个硬编码清单。整个文件换成（CRLF、纯 ASCII）：

```bat
@echo off
rem JUnit fast lane: auto-discovers every test\java\**\*Test.java, compiles it
rem into out-test and runs the classes with JUnitCore. Needs the main build
rem output out\ (run build.bat first). Keep this file pure ASCII and CRLF.
setlocal enabledelayedexpansion
cd /d "%~dp0"
call "%~dp0tools\jdk8.bat"
if not exist out\org\swelement\core\Animator.class (
  echo [pre-check] main build output out\ missing, run build.bat first
  exit /b 2
)

set "SOURCES="
set "CLASSES="
for /r test\java %%f in (*Test.java) do (
  set "fq=%%f"
  set "fq=!fq:*test\java\=!"
  set "fq=!fq:\=.!"
  set "fq=!fq:~0,-5!"
  set "SOURCES=!SOURCES! %%f"
  set "CLASSES=!CLASSES! !fq!"
)
if not defined SOURCES (
  echo no *Test.java found under test\java
  exit /b 2
)

echo [1/2] Compiling tests...
if not exist out-test mkdir out-test
"%JAVAC%" -encoding UTF-8 -cp "out;lib\junit-4.13.2.jar;lib\hamcrest-core-1.3.jar" -d out-test !SOURCES!
if errorlevel 1 (
  echo test compile FAILED
  exit /b 1
)

echo [2/2] Running JUnit suite...
"%JRUN%" -cp "out;out-test;lib\junit-4.13.2.jar;lib\hamcrest-core-1.3.jar" org.junit.runner.JUnitCore !CLASSES!
if errorlevel 1 (
  echo ========================================
  echo   DATA-LAYER TESTS FAILED
  echo ========================================
  exit /b 1
)
echo ========================================
echo   ALL DATA-LAYER TESTS PASSED
echo ========================================
exit /b 0
```

`for /r` 给出的路径相对当前目录，仓库内的路径没有空格，所以不加引号。`!fq:*test\java=!` 截掉前缀，`!fq:\=.!` 把反斜杠换成点，再去掉 `.java`。

```bash
cmd //c run-tests.bat 2>&1 | tail -4
python tools/run-checks.py --junit 2>&1 | tail -2
```

预期：两个入口跑出的 `OK (N tests)` 的 N 相同。

- [ ] **Step 2: `tools/quick-checks.py` 接上新的检查**

四处改动（行号以发布与 CI 计划执行完之后为准）：

1. `NONJAVA_MAP` 里 `("messages", {...})` 那一项加入 `"I18nKeyCheck"`。
2. `bat_identities()` 里的默认包工具名元组：加入 `"RuntimeAssertCheck"`、`"I18nKeyCheck"`、`"LayerBoundaryCheck"`，并把 `"CompositeBoundaryCheck"` 去掉。
3. `main()` 里算完 `affected` 之后（「新增 src .java 未入清单」那段注释之前）加：

```python
    # 静态门禁：产品源码有任何变更都重跑（秒级）
    if any(p.replace("\\", "/").startswith("src/org/swelement/") for p in changed):
        affected |= {t for t in ("RuntimeAssertCheck", "I18nKeyCheck", "LayerBoundaryCheck")
                     if t in ident_set}
    junit_needed = any(p.replace("\\", "/").startswith("test/java/") for p in changed)
```

4. 运行循环之后、汇总之前加 JUnit 补跑，并把失败并入汇总：

```python
    junit_failed = False
    if junit_needed:
        print("")
        print("变更涉及 test/java —— 补跑整套 JUnit：")
        cwd0 = os.getcwd()
        os.chdir(ROOT)
        try:
            junit_failed = bool(rc.cmd_junit())
        finally:
            os.chdir(cwd0)
```

把 `if failed:` 改成 `if failed or junit_failed:`，`--list-only` 分支之前加一行 `if junit_needed: print("  补跑  JUnit 整套（test/java 有变更）")`。

验证：

```bash
python tools/quick-checks.py --files test/java/org/swelement/core/EasingTest.java --list-only | tail -4
python tools/quick-checks.py --files test/java/org/swelement/core/EasingTest.java 2>&1 | tail -6
python tools/quick-checks.py --files src/org/swelement/ui/AstTag.java --list-only | tail -6
```

预期：第一条列出「补跑 JUnit 整套」；第二条以 `ALL … QUICK CHECKS PASSED` 结束且输出里有 `JUnit: OK (N tests)`；第三条的检查列表里有三个静态门禁（`LayerBoundaryCheck` 在任务 6 之后才出现）。

---

### Task 6: 分层检查推广到全部包

**Files:**
- Rename + rewrite: `tools/CompositeBoundaryCheck.java` → `tools/LayerBoundaryCheck.java`
- Modify: `run-checks.bat`（编译行 666–667、运行行 677–678）、`tools/quick-checks.py`（已在任务 5 改）
- Modify: 文档里提到 `CompositeBoundaryCheck` 的地方（`docs/components/` 下 10 篇、`docs/deep-dive/modal-stack.md` 两处、`docs/framework/composite-components.md` 三处），然后重新生成 `docs/offline.html`

- [ ] **Step 1: 改名并重写**

```bash
git mv tools/CompositeBoundaryCheck.java tools/LayerBoundaryCheck.java
```

`tools/LayerBoundaryCheck.java` 全文：

```java
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 分层门禁（开发规范 §2.1），三条检查：
 *   1. 依赖方向：五个包的产品代码只能引用「可以引用」的那些包（含全限定名的内联引用；
 *      注释和字符串字面量不算引用）。产品代码指每个文件里第一个 {@code selfCheck(} 或
 *      {@code main(} 之前的代码。存量例外登记在 {@link #EXCEPTIONS}，不得再增加；
 *      例外消失后必须从清单删掉，否则这里报 stale。
 *   2. 场景后缀词表封闭：composite 包内 {@code Ast*.java} 类名必须以
 *      Page/Dialog/Bar/Board/View/Drawer/List/Card/Log 结尾（非 Ast 前缀的契约类型豁免）。
 *   3. 组合层零 {@code setAccessible(} 反射。
 *
 * <p>用法：java -cp out LayerBoundaryCheck [项目根目录]。退出码：0 通过；1 存在违规；2 环境错误。</p>
 */
public class LayerBoundaryCheck {

    /** 包 → 可以引用的包（开发规范 §2.1 的表；引用自己总是允许的）。 */
    private static final Map<String, Set<String>> ALLOWED = new HashMap<String, Set<String>>();

    /** 存量例外（开发规范 §2.1 登记）：相对 src/org/swelement 的路径 → 允许额外引用的顶层包。 */
    private static final Map<String, String> EXCEPTIONS = new LinkedHashMap<String, String>();

    static {
        ALLOWED.put("core", new HashSet<String>());
        ALLOWED.put("chart", new HashSet<String>());
        ALLOWED.get("chart").add("core");
        ALLOWED.put("framework", new HashSet<String>());
        ALLOWED.get("framework").add("core");
        ALLOWED.put("ui", new HashSet<String>());
        ALLOWED.get("ui").add("core");
        ALLOWED.get("ui").add("chart");
        ALLOWED.get("ui").add("framework");
        ALLOWED.put("composite", new HashSet<String>());
        ALLOWED.get("composite").add("core");
        ALLOWED.get("composite").add("chart");
        ALLOWED.get("composite").add("framework");
        ALLOWED.get("composite").add("ui");

        EXCEPTIONS.put("framework/AstAbstractComponent.java", "ui");   // 静态初始化调用 AstScrollBarUI.installGlobally()
        EXCEPTIONS.put("framework/util/AstBindings.java", "ui");       // 引用 FormValueProvider
        EXCEPTIONS.put("framework/BenchRunner.java", "ui");            // 基准工具
        EXCEPTIONS.put("framework/MemoryProbe.java", "ui");
        EXCEPTIONS.put("framework/UiLargeBench.java", "ui");
        EXCEPTIONS.put("ui/AstListPage.java", "composite");            // 已废弃的薄别名
    }

    private static final Pattern TEST_ENTRY = Pattern.compile("\\bvoid\\s+(selfCheck|main)\\s*\\(");
    private static final Pattern REF = Pattern.compile("\\borg\\.swelement\\.(\\w+)\\b");
    private static final Pattern SCENE_SUFFIX =
            Pattern.compile("^Ast\\w*(Page|Dialog|Bar|Board|View|Drawer|List|Card|Log)\\.java$");
    private static final Pattern SET_ACCESSIBLE = Pattern.compile("\\.setAccessible\\s*\\(");

    private static int violations = 0;

    public static void main(String[] args) throws IOException {
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path src = root.resolve("src").resolve("org").resolve("swelement");
        if (!Files.isDirectory(src)) {
            System.err.println("ERROR: 未找到 src/org/swelement 目录（请在项目根目录运行）");
            System.exit(2);
        }
        // ① 依赖方向
        Set<String> usedExceptions = new HashSet<String>();
        for (String pkg : new String[] {"core", "chart", "framework", "ui", "composite"}) {
            Path dir = src.resolve(pkg);
            if (!Files.isDirectory(dir)) continue;
            for (Path f : collectJavaFiles(dir)) {
                usedExceptions.addAll(checkDependencyDirection(src, f, pkg));
            }
        }
        for (String stale : EXCEPTIONS.keySet()) {
            if (!usedExceptions.contains(stale)) {
                violations++;
                System.err.println("FAIL " + stale + " 例外已不再违规——从 LayerBoundaryCheck.EXCEPTIONS "
                        + "和开发规范 §2.1 的存量例外里删掉它");
            }
        }
        // ② 场景后缀词表
        checkSceneSuffix(src.resolve("composite"));
        // ③ 组合层零 setAccessible
        checkNoSetAccessible(src.resolve("composite"));

        if (violations > 0) {
            System.err.println("LayerBoundaryCheck: FAILED, " + violations + " 处违规");
            System.exit(1);
        }
        System.out.println("LayerBoundaryCheck OK");
    }

    /** 检查一个文件的产品代码部分的包引用；返回它用到的例外条目。 */
    private static Set<String> checkDependencyDirection(Path src, Path f, String pkg) throws IOException {
        Set<String> used = new HashSet<String>();
        List<String> lines = SourceScan.strip(Files.readAllLines(f, StandardCharsets.UTF_8), false);
        int cut = lines.size();
        for (int i = 0; i < lines.size(); i++) {
            if (TEST_ENTRY.matcher(lines.get(i)).find()) {
                cut = i;
                break;
            }
        }
        String rel = src.relativize(f).toString().replace('\\', '/');
        Set<String> allowed = ALLOWED.get(pkg);
        for (int i = 0; i < cut; i++) {
            Matcher m = REF.matcher(lines.get(i));
            while (m.find()) {
                String dst = m.group(1);
                if (dst.equals(pkg) || allowed.contains(dst) || !ALLOWED.containsKey(dst)) continue;
                String extra = EXCEPTIONS.get(rel);
                if (dst.equals(extra)) {
                    used.add(rel);
                    continue;
                }
                violations++;
                System.err.println("FAIL " + rel + ":" + (i + 1) + " 包依赖方向违规：" + pkg
                        + " 不得引用 " + dst + "（开发规范 §2.1）: " + lines.get(i).trim());
            }
        }
        return used;
    }

    /** 断言 composite 包内 Ast 前缀类名的场景后缀在词表内。 */
    private static void checkSceneSuffix(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            System.err.println("ERROR: 未找到 src/org/swelement/composite 目录");
            System.exit(2);
        }
        for (Path f : collectJavaFiles(dir)) {
            String name = f.getFileName().toString();
            if (!name.startsWith("Ast")) continue;   // 契约类型（DataLoader 等）不占场景后缀
            if (!SCENE_SUFFIX.matcher(name).find()) {
                violations++;
                System.err.println("FAIL " + f + " 组合层组件类名后缀必须以 Page/Dialog/Bar/Board/View/Drawer/List/Card/Log 结束: " + name);
            }
        }
    }

    /** 断言 composite 包源码无 .setAccessible( 调用。 */
    private static void checkNoSetAccessible(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            System.err.println("ERROR: 未找到 src/org/swelement/composite 目录");
            System.exit(2);
        }
        for (Path f : collectJavaFiles(dir)) {
            List<String> lines = Files.readAllLines(f, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                if (SET_ACCESSIBLE.matcher(lines.get(i)).find()) {
                    violations++;
                    System.err.println("FAIL " + f + ":" + (i + 1)
                            + " 组合层禁止 setAccessible（用基础层公开 API 承载）: " + lines.get(i).trim());
                }
            }
        }
    }

    private static List<Path> collectJavaFiles(Path dir) throws IOException {
        final List<Path> out = new ArrayList<Path>();
        Files.walkFileTree(dir, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(".java")) out.add(file);
                return FileVisitResult.CONTINUE;
            }
        });
        return out;
    }
}
```

- [ ] **Step 2: 跑一遍**

```bash
"$J/javac" -encoding UTF-8 -d out tools/SourceScan.java tools/LayerBoundaryCheck.java
"$J/java" -cp out LayerBoundaryCheck .
```

预期：`LayerBoundaryCheck OK`。报违规的话，逐条核对是不是注释或字符串里的提及被误算、或自检代码被误算——那是扫描器的问题，停下来报告；真是产品代码的新违规，也停下来报告，不要自行登记例外。

反向验证：临时把 `EXCEPTIONS` 里 `framework/AstAbstractComponent.java` 那一行注释掉再跑，应当报出 `framework/AstAbstractComponent.java:63` 的违规；验证完恢复。

- [ ] **Step 3: 门禁与文档改名**

`run-checks.bat`：666–667 行和 677–678 行里的 `CompositeBoundaryCheck` 换成 `LayerBoundaryCheck`，echo 文案改成 `Checking package layering (LayerBoundaryCheck)...`。编译行并入静态门禁那一条：

```bat
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\SourceScan.java tools\RuntimeAssertCheck.java tools\I18nKeyCheck.java tools\LayerBoundaryCheck.java >nul 2>nul
```

删掉原来单独编译 `CompositeBoundaryCheck` 的那一行，然后运行 `python tools/gate-renumber.py`。

```bash
grep -rn "CompositeBoundaryCheck" --include=*.java --include=*.bat --include=*.py . | grep -v "^./out\|^./out26\|^./target\|^./dist\|tmp-scratch"
```

预期没有输出。

文档：`docs/components/` 下 10 篇、`docs/deep-dive/modal-stack.md`、`docs/framework/composite-components.md` 里的 `CompositeBoundaryCheck` 改成 `LayerBoundaryCheck`；`composite-components.md` 第 14、32、148 行的说法从「反向 import」改成「依赖方向（全包，含全限定名内联引用）」。然后：

```bash
python docs/generate-offline.py > tmp-scratch/offline-gen.log 2>&1; tail -3 tmp-scratch/offline-gen.log
python tools/quick-checks.py > tmp-scratch/quick-c6.log 2>&1; tail -8 tmp-scratch/quick-c6.log
```

预期：离线文档重新生成（`git status` 里 `docs/offline.html` 有改动）；快检通过（含 `DocSnippetCheck`、`LayerBoundaryCheck`）。

---

### Task 7: CI 冒烟、文档对齐、全量门禁、提交

**Files:**
- Modify: `.github/workflows/ci.yml`
- Modify: `docs/superpowers/specs/component-design-guidelines.md`（§2.1、§12.1、§12.3、§14.2）、`docs/decision-log.md`（D27 末尾）、`CHANGELOG.md`

- [ ] **Step 1: CI 加冒烟步骤**

在 `ci.yml` 的「JUnit data layer」步骤之后加（发布与 CI 计划重写后的矩阵里，JDK 8 + Windows 的 `full` 套件已经经门禁跑过冒烟，这里只给 `junit` 套件的条目加）：

```yaml
      - name: Offscreen smoke (all JDKs)
        if: matrix.suite == 'junit'
        shell: bash
        run: java -Djava.awt.headless=true -cp out org.swelement.agent.SmokeCheck .
```

同时把该文件头部注释里的「JDK 11 / 17 / 21 与 Linux 只跑『编译 + JUnit 数据层』」改成「只跑『编译 + JUnit 数据层 + 离屏冒烟』」。

- [ ] **Step 2: 规范**

`component-design-guidelines.md`：

- §2.1 存量例外清单里加一条：`framework` 的基类 `AstAbstractComponent` 在静态初始化里调用 `ui.AstScrollBarUI.installGlobally()`。清单下面加一句：依赖方向由 `tools/LayerBoundaryCheck.java` 门禁断言，范围是全部五个包的产品代码，注释和字符串里的提及不算。
- §12.1 第二条：`类名用 \`<类名>Check\`` 改为 `类名用 \`<类名>Test\``，去掉「迁移中」，并在句末加：`run-tests.bat` 和 `run-checks.py --junit` 都自动发现 `test/java` 下的 `*Test`；快检在 `test/java` 有变更时补跑整套 JUnit。
- §12.1 第三条末尾加：运行期 `assert` 由门禁 `tools/RuntimeAssertCheck.java` 把关（自检入口之前的产品代码不得出现 `assert`；测试辅助方法以 `assert` 开头命名）。
- §12.1 第四条：去掉「迁移中」，改成：对比度断言写在检查代码里，不写在绘制方法里。绘制路径里现有的对比度检查（`ElementTheme.assertContrast`）和规则检查（`ElementTheme.check`）保留，默认跟随 `-ea`，`-Dswing.element.checks=false` 关闭；之后逐步移出。门禁运行时不要设置这个属性：自检里的 `assertContrast` 会全部空过，对比度覆盖悄悄变成零。
- §12.3 加一条：离屏冒烟检查 `org.swelement.agent.SmokeCheck` 只断言不抛异常、不做像素断言，在 JDK 8、11、17、21 上运行。

- [ ] **Step 3: 决策日志与 CHANGELOG**

`docs/decision-log.md` 的 D27 末尾追加：

```markdown
**D27 补充裁定 · 测试分离第 0 期（2026-12-07）**

1. **测试类命名 `<类名>Test`**。规范 §12.1 原写 `<类名>Check` 是笔误：`run-checks.py --junit` 和 Maven 默认的测试发现模式都是 `*Test`，现有测试也都是这个命名。
2. **开发期检查统一走 `swing.element.checks` 开关**（默认跟随 `-ea`）。产品代码里不再有 `assert`，由 `RuntimeAssertCheck` 把关；必须生效的检查改成显式异常（`AstQrCode` 的布码不变量、`AstTreeSelect` 的搜索框查找）。
3. **`AnimatedPopup.setVisible(true)` 抛 `UnsupportedOperationException`**。原来不开 `-ea` 时是静默空操作。全库没有任何内部路径这么调用，外部使用方也只调 `setVisible(false)`。
4. **缺键返回键名并告警一次**。`AstMessages.get` 的 javadoc 约定「永不抛」，原来在 `-ea` 下却会断言失败。告警现在直写 `System.err`，批次二迁到 `AstLog`。原来靠这条断言在自检里发现的键名笔误，改由门禁 `I18nKeyCheck` 静态发现；实参是变量的那十来处查不到，由各组件自检的文案断言覆盖。
5. **新登记一处存量例外**：`framework/AstAbstractComponent` 静态初始化调用 `ui.AstScrollBarUI.installGlobally()`。写 §2.1 时漏登了。长期的解法是把 `AstScrollBarUI` 下沉到 framework、ui 包留一个废弃的薄别名，排到触碰这个类的时候做。
6. **冒烟检查只断言不抛异常**，不做像素断言，这样它不依赖字体栅格，能在多个 JDK 和无显示环境上跑。无显示环境下构造不了的组件单独计数，不算失败。
```

`CHANGELOG.md` 在 `## [未发布]` 下第一条位置插入：

```markdown
- **行为变更 · refactor(core,framework): 测试分离第 0 期（决策日志 D27 补充裁定）**——
  `AnimatedPopup.setVisible(true)` 由「不开 `-ea` 时静默空操作」改为抛 `UnsupportedOperationException`；
  文案缺键改为返回键名并告警一次（原来 `-ea` 下抛断言错误）；绘制路径上的开发期检查（对比度等）
  可用 `-Dswing.element.checks=false` 关闭，默认行为不变；产品代码里不再有 `assert`。
  **新增**门禁四项：`RuntimeAssertCheck`（产品代码零 assert）、`I18nKeyCheck`（字面量文案键必须有定义）、
  `LayerBoundaryCheck`（五个包的依赖方向，取代只查组合层的 `CompositeBoundaryCheck`）、离屏冒烟
  `SmokeCheck`（在 JDK 8 之外的运行时和 CI 上跑）；`run-tests.bat` 改为自动发现 `*Test`，快检在
  `test/java` 有变更时补跑 JUnit。
```

- [ ] **Step 4: 文档门禁与全量门禁**

```bash
python docs/generate-offline.py > tmp-scratch/offline-gen.log 2>&1; tail -3 tmp-scratch/offline-gen.log
python tools/run-checks.py > tmp-scratch/gate-c.log 2>&1; tail -6 tmp-scratch/gate-c.log
python tools/run-checks.py --junit 2>&1 | tail -2
cmd //c run-tests.bat 2>&1 | tail -3
```

全量门禁后台运行。预期：`ALL N CHECKS PASSED`；两个 JUnit 入口的 `OK (N tests)` 的 N 相同。

- [ ] **Step 5: 提交**

门禁通过后分两次提交。第一次是代码与门禁：

```bash
git add src/org/swelement/core/ElementTheme.java src/org/swelement/core/AnimatedPopup.java src/org/swelement/agent/SmokeCheck.java src/org/swelement test/java tools/SourceScan.java tools/RuntimeAssertCheck.java tools/I18nKeyCheck.java tools/LayerBoundaryCheck.java tools/CompositeBoundaryCheck.java tools/quick-checks.py run-tests.bat run-checks.bat
git commit -F- <<'EOF'
refactor(core,framework): 测试分离第 0 期——产品代码去掉运行期 assert（AnimatedPopup.setVisible(true)
改抛异常、缺键改告警、开发期检查统一走 swing.element.checks 开关）；新增门禁 RuntimeAssertCheck、
I18nKeyCheck、LayerBoundaryCheck（取代 CompositeBoundaryCheck）与离屏冒烟 SmokeCheck；
run-tests.bat 自动发现 *Test，快检对 test/java 变更补跑 JUnit
EOF
```

第二次是 CI 与文档：

```bash
git add .github/workflows/ci.yml docs CHANGELOG.md
git commit -m "docs(standards,ci): 规范 §2.1/§12/§14.2 对齐测试分离第 0 期、决策日志 D27 补充裁定、CI 加离屏冒烟"
```

`git add` 一个已被 `git mv` 改名的旧路径不会出错（它已不在索引里）；如果报错就去掉那个路径。提交后执行 `git status --short`，预期为空。不要推送。

---

## 自检记录

- 规格覆盖：设计文档 §5「批次一 · 3」的六件事逐一对应——`setVisible(true)` 抛异常（任务 2）、缺键不再靠断言（任务 3）、对比度断言加开关（任务 1）、冒烟检查并接入多 JDK 的 CI（任务 4、7）、新增检查走 JUnit 的通道（任务 5，命名约定在任务 7 写进规范）、分层检查推广到全部包（任务 6）。
- 规格之外补的三样，都是「去掉断言」的直接后果：`RuntimeAssertCheck`（否则新的运行期 assert 还会长回来）、`I18nKeyCheck`（缺键断言拿掉后门禁需要别的方式发现键名笔误）、其余运行期 assert 的处理（规格只点名了两处，调查发现还有十来处）。
- 不在本计划内：把 `AstScrollBarUI` 下沉到 framework（要先做废弃别名，单独排期）；绘制路径里的对比度检查移到检查代码里（规范写的是「之后逐步移出」）；在 JDK 11、17、21 上的实跑结果（等 CI 推送之后观察）。

## 修订记录（执行中发现，2026-12-07）

| # | 计划原文 | 执行中的实际情况 | 处理 |
|---|---|---|---|
| 1 | 「背景事实」列出的运行期 `assert` 位置 | 漏了 `SelfCheckBase.forceGc`（在第一个 `selfCheck` 之前的产品方法） | 并入任务 1，改 `ElementTheme.check` |
| 2 | 「PrintUtil 两处」等值钉 | 实为一条跨两行的 `assert` | 实际 8 处等值钉 + 2 处显式异常 |
| 3 | `RuntimeAssertCheck` 的逐字代码 | 内部类的空 `selfCheck` 覆盖把分界提前；构造器这类声明正则认不出，里面的 `assert` 会沿用上一个方法的豁免 | 跳过同一行内写完的空声明；认不出的声明也重置「当前方法」 |
| 4 | `ElementTheme` 三段新代码「放在原位置」 | 按字面插入会让旧 javadoc 悬空 | 旧 javadoc 贴回方法上并合并 |
| 5 | 探针编译行 | 缺 `-cp out` | 补上 |
| 6 | 任务 3 的决策记录「实参是变量的键由各组件自检的文案断言覆盖」 | 不成立：那些自检拿同一个键的两端做比较，缺键时照样通过 | `run-checks.py` 加缺键告警钩子 |
| 7 | 任务 4：工厂的限制登记 `SKIP` | 一批条目是反射工厂采样太保守，带必选参数的组件构造不过 | 按现状接受；改善采样另行安排。孤儿监听器的根因不动 |
| 8 | 任务 4：分诊时修掉的缺陷 | 没有回归测试 | 评审后补 `AstCloseButtonTest`、`AstAbstractComponentTest` |
| 9 | 任务 5：「`for /r` 给出的路径相对当前目录，仓库内的路径没有空格」 | `for /r` 给绝对路径，仓库在 `D:\Program Files\` 下 | 源文件列表加引号 |
| 10 | 任务 5：JUnit 补跑「加在运行循环之后」 | 没有其它检查可跑时函数提前返回，补跑跑不到 | 提前返回加上 `not junit_needed` |
| 11 | 任务 5：横幅 `DATA-LAYER TESTS` | 自动发现之后不再只有数据层测试 | 改为 `JUNIT TESTS` |
| 12 | 任务 5：`--junit` 按 `out-test` 的 class 发现 | 与 `run-tests.bat` 不对称，已删除测试的旧 class 会被跑 | 改为按 `*Test.java` 源文件推导 |
| 13 | 任务 6：`git mv` | 实现者不动索引 | 文件系统改名 |
| 14 | 任务 6：`LayerBoundaryCheck` 的分界规则 | 没带上「跳过空声明」，有一批文件的分界与 `RuntimeAssertCheck` 不同 | 分界计算收进 `SourceScan` 共用 |
| 15 | 任务 6：不在分层表里的顶层包直接跳过 | 产品代码引用 `demo`、`agent` 不会被报 | 收紧为违规（现状 0 处） |
| 16 | 门禁里新增的编译行 | 没有失败门 | 补 `|| set /a FAILED+=1`（两条旧编译行一并补） |
