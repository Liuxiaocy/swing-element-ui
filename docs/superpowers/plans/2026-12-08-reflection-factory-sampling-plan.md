# 反射工厂的构造参数合成 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让反射工厂能构造组件目录里所有带公共构造器的组件，离屏冒烟和 MCP/命令行的 `render` 因此覆盖到它们。

**Architecture:** `UiRenderTool.instantiate` 在无参构造缺失时，依次试定向样本、稀疏默认值、富默认值，前一步成了就不再往下走；三步都被拒时抛稀疏那一层的异常。第一层的 `defaultArg`/`sampleOf` 不动，富默认值是独立的新函数，按构造器的泛型参数类型取值。`SmokeCheck.SKIP` 删掉「构造必选参数合不出」一类，并用一条 JUnit 钉住这张表的口径。

**Tech Stack:** Java 8、JUnit 4、Python 3。

**Spec:** `docs/superpowers/specs/2026-12-08-reflection-factory-sampling-design.md`；规范 `docs/superpowers/specs/component-design-guidelines.md` §12.1、§12.3。

## Global Constraints

- JDK 8 是基准工具链（`C:\Program Files\Java\jdk1.8.0_311\bin`）。提交前必须跑全量门禁（后台运行，约 10 分钟）：`build.bat` → `python tools/run-checks.py` → `python tools/run-checks.py --junit` → `run-tests.bat`。
- **不按任务单独提交。** 由最后的任务统一跑门禁、统一提交，在 main 上，不推送。
- Java 源文件和多数 Markdown 是 CRLF；新写的 Java 文件先用 LF 写、再转 CRLF（`python tmp-scratch/to-crlf.py <file>`）。改动保持原换行符，按字节核对。
- 编译和自检串行执行：动手前确认没有别的编译或自检在跑。不要结束任何不是自己启动的 Java 进程，尤其不要碰 `org.swelement.mcp.McpServer`。
- 新增检查写成 JUnit，放 `test/java/org/swelement/agent/`，用 `org.junit.Assert` 断言，不开窗口，不断言像素，不依赖字体栅格和运行机器的默认设置。已有的 `selfCheck` 只能改已有断言（`UiRenderTool.selfCheck` 是门禁项，本计划不改它）。
- 文档里不手写数量；取证数字只在设计文档和 CHANGELOG 里作为当时的快照出现。
- 提交格式 `<type>(<scope>): 中文描述`。

## 背景事实（实现时不要偏离）

- `UiRenderTool`（`src/org/swelement/agent/`）里与工厂有关的方法都是包私有静态方法：`instantiate(Class<?>)`（`throws Exception`，无参构造缺失时抛 `NoSuchMethodException` 进 else 分支；没有公共构造抛 `IllegalStateException("无可公共调用的构造器: " + 类名)`）、`bestPublicConstructor(Class<?>)`、`defaultArg(Class<?>)`（私有）、`sampleOf(Class<?>, int)`。
- `sampleOf` 和 `defaultArg` 被 `UiRenderTool.selfCheck`（门禁项，`-ea`）的若干断言钉着，其中一条是 `BulletRow[]` 采样为长度 0 的数组。这两个方法一行都不能改。
- `SmokeCheck.runOnEdt(String fqcn)`（包私有）在 EDT 上做完整练习：`instantiate` → 360×240 深布局绘制 → 逐个切到其它主题绘制 → 切英文绘制 → 恢复。通过返回 null，失败返回 `FAILED: <异常>`。`SmokeCheck.main` 在练习期间用 `Animator.setAnimationsEnabled(false)` 关掉动画。
- `SmokeCheck.SKIP` 是 `private static final Map<String, String>`，在 `static` 块里分三段登记：非 `JComponent` 的 8 条、无公共构造器的 5 条、「构造必选参数合不出」的 32 条。
- 工厂只对类名以 `org.swelement.` 开头的具体类递归合成，所以测试里的探针类要放在 `org.swelement.agent` 包（测试类本身就是这个包）。
- `AstButton` 没有无参构造，`AstButton("")` 是它的稀疏路径；`getText()` 返回构造时传入的文字。
- 定向样本要用到的 API：
  - `AstBulletChart(BulletRow... rows)`；`BulletRow(String label, double actual, double target, double min, double max, double... rangeBreaks)`；`getRowCount()`。
  - `AstCarousel(List<SlidePainter> slides)`；`SlidePainter` 是接口，`void paint(Graphics2D g, int w, int h)`；`getSlideCount()`。
  - `AstGauge(double value, double min, double max)`；`getValue()`。
  - `AstImage(Image image, int thumbWidth, int thumbHeight)`，缩略尺寸至少 8。
  - `SankeyData` 有无参构造；`addNode(String)`、`addLink(String src, String dst, double value)`；`AstSankey(SankeyData data)`。
  - `AstTable(Column... cols)`；`Column(String title, int width)`；`getColumnCount()`。
  - `TreemapNode.leaf(String name, double value)`（value 必须 > 0）、`TreemapNode.group(String name, List<TreemapNode> children)`（children 非空）；`AstTreemap(TreemapNode root)`；构造后 `getCurrentNode()` 就是根。
- `docs/superpowers/` 下的文档不受文档门禁校验；`docs/deep-dive`、`docs/tutorial` 的文档受 `DocSnippetCheck` 校验（链接必须存在）。
- `docs/offline.html` 由 `python docs/generate-offline.py` 生成，文档改动后重新生成。
- 单跑一个依赖产品类的 JUnit 类：`python tmp-scratch/run-agent-test.py . <测试源路径> <FQCN>`（不重建 `out/`）。改了 `src/org/swelement/agent/` 下的类之后，先手工编译进 `out/`：`javac -encoding UTF-8 -cp out -d out src/org/swelement/agent/UiRenderTool.java src/org/swelement/agent/SmokeCheck.java`。

## 文件结构

| 文件 | 职责 | 任务 |
|---|---|---|
| `src/org/swelement/agent/UiRenderTool.java` | 反射工厂：合成顺序、富默认值、定向样本 | 1 |
| `test/java/org/swelement/agent/UiRenderToolTest.java`（新） | 工厂行为与 `SKIP` 口径的 JUnit 检查 | 1、2 |
| `src/org/swelement/agent/SmokeCheck.java` | `SKIP` 删掉第三类，加只读访问器 | 2 |
| `docs/deep-dive/agent-architecture.md`、`docs/tutorial/12-faq.md`、`docs/tutorial/13-agent-programming.md`、`CHANGELOG.md`、`docs/decision-log.md`、`docs/offline.html` | 文档对齐 | 3 |

---

### Task 1: 工厂的合成顺序、富默认值与定向样本

**Files:**
- Create: `test/java/org/swelement/agent/UiRenderToolTest.java`
- Modify: `src/org/swelement/agent/UiRenderTool.java`（imports；替换 `instantiate`，在它和 `bestPublicConstructor` 之间加新方法）

**Interfaces:**
- Consumes: `UiRenderTool.instantiate(Class<?>)`、`SmokeCheck.runOnEdt(String)`、`Animator.isAnimationsEnabled()` / `setAnimationsEnabled(boolean)`
- Produces: `UiRenderTool.instantiate` 的新行为（见设计 §3.1）；任务 2 的测试沿用本任务的 `make` 辅助方法

- [ ] **Step 1: 确认没有别的编译或自检在跑，`out/` 是最新的**

Run（Git Bash，仓库根）: `ls -la out/org/swelement/agent/UiRenderTool.class && git status --short && echo "exit=$?"`
Expected: class 文件存在；`git status` 无输出。

- [ ] **Step 2: 写失败的测试**

Create `test/java/org/swelement/agent/UiRenderToolTest.java`:

```java
package org.swelement.agent;

import java.awt.Component;
import java.awt.image.ImageProducer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.JPanel;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.swelement.core.Animator;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.ui.AstBulletChart;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCarousel;
import org.swelement.ui.AstGauge;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTreemap;

/**
 * 反射工厂的构造参数合成：稀疏默认值、富默认值、定向样本。
 * <p>
 * 设计文档：{@code docs/superpowers/specs/2026-12-08-reflection-factory-sampling-design.md}。
 * 只断言构造结果和构造器拿到的实参，绘制沿用 {@link SmokeCheck} 的离屏练习——不断言像素、
 * 不依赖字体栅格、不开窗口。探针类都放在本包里：工厂只对 {@code org.swelement.*} 的具体类递归合成。
 */
public class UiRenderToolTest {

    /** 此前登记在 SmokeCheck.SKIP 里、靠富默认值就能构造并绘制出来的目录条目。 */
    private static final String[] BY_RICH_DEFAULTS = {
        "org.swelement.composite.AstAndonBoard",
        "org.swelement.composite.AstApprovalView",
        "org.swelement.composite.AstChecklistCard",
        "org.swelement.composite.AstDescCard",
        "org.swelement.composite.AstDeviceMonitorView",
        "org.swelement.composite.AstFormList",
        "org.swelement.composite.AstHandoverLog",
        "org.swelement.composite.AstIqcCard",
        "org.swelement.composite.AstKpiBoard",
        "org.swelement.composite.AstScheduleBoard",
        "org.swelement.composite.AstSectionCard",
        "org.swelement.composite.AstToolLifeView",
        "org.swelement.ui.AstAnchor",
        "org.swelement.ui.AstBarcode",
        "org.swelement.ui.AstCascader",
        "org.swelement.ui.AstDescriptions",
        "org.swelement.ui.AstGrid",
        "org.swelement.ui.AstInputNumber",
        "org.swelement.ui.AstQrCode",
        "org.swelement.ui.AstResult",
        "org.swelement.ui.AstSplit",
        "org.swelement.ui.AstSteps",
        "org.swelement.ui.AstTimeline",
        "org.swelement.ui.AstTour",
        "org.swelement.ui.AstWatermark",
    };

    /** 构造参数之间的约束没法按类型表达、由工厂里的定向样本构造的目录条目。 */
    private static final String[] BY_DIRECTED_SAMPLE = {
        "org.swelement.ui.AstBulletChart",
        "org.swelement.ui.AstCarousel",
        "org.swelement.ui.AstGauge",
        "org.swelement.ui.AstImage",
        "org.swelement.ui.AstSankey",
        "org.swelement.ui.AstTable",
        "org.swelement.ui.AstTreemap",
    };

    private final List<JComponent> made = new ArrayList<JComponent>();
    private boolean animationsBefore;

    @Before
    public void disableAnimationsAndResetProbes() {
        // 与 SmokeCheck.main 同一条件：切主题直接跳到终值，不引入动画时序
        animationsBefore = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        // 探针的静态记录：每个测试开始前清零，不依赖方法执行顺序
        RichProbe.titles.clear();
        Picky.titles.clear();
        RichProbe.seen = null;
        GapProbe.seen = null;
    }

    @After
    public void restoreAnimations() {
        Animator.setAnimationsEnabled(animationsBefore);
    }

    @After
    public void disposeMade() {
        for (JComponent c : made) {
            if (c instanceof AstAbstractComponent) ((AstAbstractComponent) c).dispose();
        }
        made.clear();
    }

    @Test
    public void componentsWithRequiredConstructorArgsSurviveTheSmokeExercise() {
        StringBuilder failed = new StringBuilder();
        for (String[] group : new String[][] { BY_RICH_DEFAULTS, BY_DIRECTED_SAMPLE }) {
            for (String fqcn : group) {
                String result = SmokeCheck.runOnEdt(fqcn);
                if (result != null) failed.append(fqcn).append(" -> ").append(result).append('\n');
            }
        }
        Assert.assertEquals("应当能实例化、绘制，逐个切主题、切英文各绘制一遍", "", failed.toString());
    }

    @Test
    public void sparseDefaultsWinWheneverTheConstructorAcceptsThem() throws Exception {
        // 构造器接受空串：拿到的仍是稀疏默认值，不会被换成 "Sample"
        Assert.assertEquals("", make(AstButton.class).getText());
        // 有无参构造时连合成都不合成
        Assert.assertEquals("zero", make(WithZeroArg.class).tag);
    }

    @Test
    public void sparseArgsAreTriedBeforeRichArgs() throws Exception {
        make(RichProbe.class);
        Assert.assertEquals(Arrays.asList("", "Sample"), RichProbe.titles);
    }

    @Test
    public void richDefaultsReplaceEveryEmptySparseValue() throws Exception {
        make(RichProbe.class);
        Object[] a = RichProbe.seen;
        Assert.assertEquals("Sample", a[0]);
        Assert.assertEquals(Integer.valueOf(1), a[1]);
        Assert.assertEquals(Long.valueOf(1L), a[2]);
        Assert.assertEquals(Double.valueOf(1d), a[3]);
        Assert.assertEquals(Float.valueOf(1f), a[4]);
        Assert.assertEquals(Character.valueOf('A'), a[5]);
        Assert.assertEquals(Boolean.TRUE, a[6]);
        Assert.assertEquals(Byte.valueOf((byte) 1), a[7]);
        Assert.assertEquals(Short.valueOf((short) 1), a[8]);
        Assert.assertTrue("数组的元素可合成时应有一个", Arrays.equals(new int[] { 1 }, (int[]) a[10]));
        Assert.assertEquals(1, ((List<?>) a[11]).size());
        Item item = (Item) ((List<?>) a[11]).get(0);
        Assert.assertEquals("库内类型按富默认值递归合成", "Sample", item.name);
        Assert.assertTrue("库内类型的参数合不出富值时沿用稀疏默认值（这里是空 Map）", item.tags.isEmpty());
        @SuppressWarnings("unchecked")
        List<Object> names = (List<Object>) a[9];
        names.add("Another");   // 组件在构造器里就地改列表的不在少数，列表必须是可变的
        Assert.assertEquals(Arrays.asList("Sample", "Another"), names);
    }

    @Test
    public void richDefaultsKeepWhatSparseDefaultsAlreadyProvide() throws Exception {
        make(GapProbe.class);
        Object[] a = GapProbe.seen;
        Assert.assertEquals("Sample", a[0]);
        Assert.assertTrue("元素合不出来的列表仍是空列表，不是 null", ((List<?>) a[1]).isEmpty());
        Assert.assertTrue("稀疏默认值给的空 Map 原样保留", ((Map<?, ?>) a[2]).isEmpty());
        Assert.assertEquals("顶层参数富默认值合不出来时（泛型数组）沿用稀疏默认值", 1, ((Object[]) a[3]).length);
        Assert.assertNull("不是组件的 JDK 类型（Object）沿用稀疏默认值，不塞 JPanel", a[4]);
        Assert.assertTrue("能装下 JPanel 的组件类型给一个 JPanel", a[5] instanceof JPanel);
    }

    @Test
    public void componentRejectingEverySampleReportsItsOwnMessage() throws Exception {
        try {
            UiRenderTool.instantiate(Picky.class);
            Assert.fail("Picky 的构造器一律拒绝，工厂应当抛出");
        } catch (Exception e) {
            Throwable root = e;
            while (root.getCause() != null) root = root.getCause();
            Assert.assertEquals(IllegalArgumentException.class, root.getClass());
            Assert.assertEquals("报的是稀疏那一层拿到的实参对应的消息", "picky: ", root.getMessage());
        }
        Assert.assertEquals("富默认值也试过了", Arrays.asList("", "Sample"), Picky.titles);
    }

    @Test
    public void selfReferencingLibraryClassDoesNotRecurseForever() throws Exception {
        Assert.assertEquals("Sample", make(Ring.class).title);
    }

    @Test
    public void classWithoutPublicConstructorIsStillRejected() throws Exception {
        try {
            UiRenderTool.instantiate(Sealed.class);
            Assert.fail("没有公共构造器应当抛出");
        } catch (IllegalStateException e) {
            Assert.assertEquals("无可公共调用的构造器: " + Sealed.class.getName(), e.getMessage());
        }
    }

    @Test
    public void directedSamplesFeedClassesWhoseArgsConstrainEachOther() throws Exception {
        Assert.assertEquals(1, make(AstBulletChart.class).getRowCount());
        Assert.assertEquals(1, make(AstCarousel.class).getSlideCount());
        Assert.assertEquals(60d, make(AstGauge.class).getValue(), 0d);
        Assert.assertEquals(2, make(AstTable.class).getColumnCount());
        Assert.assertEquals("Sample", make(AstTreemap.class).getCurrentNode().getName());
    }

    @Test
    public void skipTableOnlyHoldsEntriesTheFactoryCannotInstantiate() throws Exception {
        StringBuilder wrong = new StringBuilder();
        for (String fqcn : SmokeCheck.skipTable().keySet()) {
            Class<?> k = Class.forName(fqcn);
            boolean notComponent = !JComponent.class.isAssignableFrom(k);
            boolean noPublicConstructor = k.getConstructors().length == 0;
            if (!notComponent && !noPublicConstructor) wrong.append(fqcn).append('\n');
        }
        Assert.assertEquals("SKIP 只收不是组件的、或没有公共构造器的条目；构造参数合不出来应当补工厂",
                "", wrong.toString());
    }

    /** 经工厂实例化，测试结束时销毁（注销主题、语言监听）。 */
    private <T> T make(Class<T> type) throws Exception {
        JComponent c = UiRenderTool.instantiate(type);
        made.add(c);
        return type.cast(c);
    }

    public static final class WithZeroArg extends JPanel {
        final String tag;
        public WithZeroArg() { tag = "zero"; }
        public WithZeroArg(String title) { tag = title; }
    }

    /** 记下每次构造拿到的实参；空标题或零数量一律拒绝，逼工厂走到富默认值。 */
    public static final class RichProbe extends JPanel {
        static final List<String> titles = new ArrayList<String>();
        static Object[] seen;
        public RichProbe(String title, int i, long l, double d, float f, char c, boolean b,
                         byte y, short h, List<String> names, int[] numbers, List<Item> items) {
            titles.add(title);
            seen = new Object[] { title, i, l, d, f, c, b, y, h, names, numbers, items };
            if (title.isEmpty() || i < 1) {
                throw new IllegalArgumentException("title must not be empty, count at least 1");
            }
        }
    }

    public static final class Item {
        final String name;
        final Map<String, String> tags;
        public Item(String name, Map<String, String> tags) {
            if (name.isEmpty() || tags == null) {
                throw new IllegalArgumentException("name must not be empty; tags must not be null");
            }
            this.name = name;
            this.tags = tags;
        }
    }

    /** 标题非空、引用参数非 null 才接受。列表的元素、泛型数组的元素都合成不出来；
     *  另有 Object 和 Component 两个参数，用来钉住「给不给 JPanel」的边界。 */
    public static final class GapProbe extends JPanel {
        static Object[] seen;
        public GapProbe(String title, List<ImageProducer> unusable, Map<String, String> table,
                        List<String>[] matrix, Object anything, Component child) {
            seen = new Object[] { title, unusable, table, matrix, anything, child };
            if (title.isEmpty() || unusable == null || table == null || matrix == null || child == null) {
                throw new IllegalArgumentException("title must not be empty; reference args must not be null");
            }
        }
    }

    public static final class Picky extends JPanel {
        static final List<String> titles = new ArrayList<String>();
        public Picky(String title) {
            titles.add(title);
            throw new IllegalArgumentException("picky: " + title);
        }
    }

    /** 自引用：构造器要一个同类型的参数。 */
    public static final class Ring extends JPanel {
        final String title;
        public Ring(String title, Ring next) {
            if (title.isEmpty()) throw new IllegalArgumentException("title must not be empty");
            this.title = title;
        }
    }

    public static final class Sealed {
        private Sealed() { }
    }
}
```

Then: `python tmp-scratch/to-crlf.py test/java/org/swelement/agent/UiRenderToolTest.java`

- [ ] **Step 3: 运行测试，确认失败**

Run: `python tmp-scratch/run-agent-test.py . test/java/org/swelement/agent/UiRenderToolTest.java org.swelement.agent.UiRenderToolTest; echo "exit=$?"`

Expected: 编译通过；`Tests run: 9, Failures: 7`。通过的只有 `classWithoutPublicConstructorIsStillRejected` 和 `sparseDefaultsWinWheneverTheConstructorAcceptsThem`（现有行为）；其余失败信息是各组件构造器的校验消息（`title must not be null or empty`、`min must be < max`、`rows must not be null or empty`……）或 `Arrays.asList("", "Sample")` 之类的断言不符。`selfReferencingLibraryClassDoesNotRecurseForever` 失败的原因不是断言，是 `StackOverflowError`——这暴露了稀疏层的一个存量缺陷，见 Step 4c。

- [ ] **Step 4: 实现**

4a. `src/org/swelement/agent/UiRenderTool.java` 的 imports 换成：

```java
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.swelement.chart.SankeyData;
import org.swelement.chart.TreemapNode;
import org.swelement.core.Animator;
import org.swelement.core.theme.ThemeManager;
import org.swelement.demo.ShowcaseRegistry;
import org.swelement.framework.util.ChartExportUtil;
import org.swelement.framework.util.MiniJson;
import org.swelement.ui.AstBulletChart;
import org.swelement.ui.AstCarousel;
import org.swelement.ui.AstGauge;
import org.swelement.ui.AstImage;
import org.swelement.ui.AstSankey;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTreemap;
```

4b. 把现有的 `instantiate`（连同它的 javadoc，从 `/** L1 反射工厂：优先公共无参构造` 到方法结束的 `}`）整体替换成下面这段（放在 `instantiate` 和 `bestPublicConstructor` 之间）：

```java
    /** L1 反射工厂：优先公共无参构造（全目录仅 AstCrudPage/AstListPage 有）。缺失时取参数最少的
     *  <b>公共</b>构造（{@link Class#getConstructor} 口径——{@code getDeclaredConstructor} 会命中
     *  私有构造、newInstance 必抛 IllegalAccessException），依次试下面三步，前一步成了就不再往下走
     *  （设计：docs/superpowers/specs/2026-12-08-reflection-factory-sampling-design.md）：
     *  <ol>
     *  <li>{@link #directedSample}：登记过的类用工厂里手写的有效实参——参数之间有通用规则表达不了的
     *      约束，或者空数据能构造、绘制才报错</li>
     *  <li>稀疏默认值（{@link #defaultArg}）：boolean→false、数值→0、char→空格、String→""、
     *      枚举→首常量、库内类型走 {@link #sampleOf} 采样（A3 反馈修复：AstButton("测试")→
     *      AstButton("")）、其余引用→null</li>
     *  <li>富默认值（{@link #richArg}）：String→"Sample"、数值→1、boolean→true、char→'A'、
     *      数组与列表含一个元素——构造器校验「非空」「至少一个」「≥ 1」时稀疏值必被拒，这一步才用得上</li>
     *  </ol>
     *  稀疏和富都被拒时抛的是<b>稀疏那一层</b>的异常，也就是构造器自己的校验消息：富默认值是尽力而为，
     *  它失败的原因对调用方没有诊断价值。定向样本自己抛的异常直接上抛——被登记为一定有效的东西失败了，
     *  说明工厂写错了。走到富默认值时构造器已经跑过一遍（被拒的那次可能已经向主题、语言注册表登记），
     *  富默认值会让它再跑一遍——这是开发工具自己承担的代价。
     *  最短参数并列时按「参数类型全名拼接」字典序稳定化（getConstructors 顺序是
     *  JVM 返回序、跨运行不保证——并列时选定哪个构造须可复现，P2-2.2）。 */
    static JComponent instantiate(Class<?> k) throws Exception {
        try {
            return (JComponent) k.getConstructor().newInstance();
        } catch (NoSuchMethodException noZeroArg) {
            Constructor<?> best = bestPublicConstructor(k);
            if (best == null) throw new IllegalStateException("无可公共调用的构造器: " + k.getName());
            JComponent directed = directedSample(k);
            if (directed != null) return directed;
            Exception sparseFailure;
            try {
                return construct(best, false);
            } catch (Exception e) {
                sparseFailure = e;
            }
            try {
                return construct(best, true);
            } catch (Exception richAlsoFailed) {
                throw sparseFailure;
            }
        }
    }

    /** 按选定的公共构造合成实参并调用。rich 为 false 用稀疏默认值，为 true 用富默认值。 */
    private static JComponent construct(Constructor<?> best, boolean rich) throws Exception {
        Type[] types = best.getGenericParameterTypes();
        Class<?>[] params = best.getParameterTypes();
        Object[] argv = new Object[types.length];
        for (int i = 0; i < argv.length; i++) {
            if (!rich) {
                argv[i] = defaultArg(params[i]);
                continue;
            }
            argv[i] = richOrDefault(types[i], params[i], 0, newBuildingSet());
        }
        return (JComponent) best.newInstance(argv);
    }

    /** 新建的「正在合成中的库内类」集合（按同一性比较）——稀疏层的 {@link #sampleOf} 与富层的
     *  {@link #richArg} 共用的防环标记：正在合成中的类不再递归。每次合成尝试各用一个。 */
    private static Set<Class<?>> newBuildingSet() {
        return Collections.newSetFromMap(new IdentityHashMap<Class<?>, Boolean>());
    }

    /** 定向样本：构造参数之间有通用规则表达不了的约束的组件，在这里手写一份有效的实参。
     *  没有登记的类返回 null。排在稀疏默认值之前，是因为 AstSankey 用空数据能构造、要到绘制才
     *  报「至少一个节点」，排在后面就永远轮不到它。 */
    private static JComponent directedSample(Class<?> k) {
        if (k == AstBulletChart.class) {
            return new AstBulletChart(new AstBulletChart.BulletRow("Sample", 60, 80, 0, 100));
        }
        if (k == AstCarousel.class) {
            List<AstCarousel.SlidePainter> slides = new ArrayList<AstCarousel.SlidePainter>();
            slides.add(new AstCarousel.SlidePainter() {
                @Override public void paint(Graphics2D g, int w, int h) { paintPlaceholder(g, w, h); }
            });
            return new AstCarousel(slides);
        }
        if (k == AstGauge.class) return new AstGauge(60, 0, 100);
        if (k == AstImage.class) return new AstImage(placeholderImage(), 96, 64);
        if (k == AstSankey.class) {
            SankeyData data = new SankeyData();
            data.addNode("A");
            data.addNode("B");
            data.addLink("A", "B", 1);
            return new AstSankey(data);
        }
        if (k == AstTable.class) {
            return new AstTable(new AstTable.Column[] {
                    new AstTable.Column("Sample", 120), new AstTable.Column("Detail", 160) });
        }
        if (k == AstTreemap.class) {
            return new AstTreemap(TreemapNode.group("Sample",
                    Arrays.asList(TreemapNode.leaf("A", 3), TreemapNode.leaf("B", 2))));
        }
        return null;
    }

    /** 占位内容：浅色底上一个深色块。定向样本里的幻灯片（AstCarousel）和占位图（AstImage）共用。 */
    private static void paintPlaceholder(Graphics2D g, int w, int h) {
        g.setColor(PLACEHOLDER_BACKDROP);
        g.fillRect(0, 0, w, h);
        g.setColor(PLACEHOLDER_BLOCK);
        g.fillRect(w / 4, h / 4, w / 2, h / 2);
    }

    private static BufferedImage placeholderImage() {
        BufferedImage img = new BufferedImage(96, 64, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            paintPlaceholder(g, 96, 64);
        } finally {
            g.dispose();
        }
        return img;
    }

    /** 富默认值：把稀疏默认值里的「空」换成最小的非空值——String→"Sample"、数值→1、
     *  boolean→true、char→'A'；数组与 List/Collection 的元素按同样规则可合成时给一个，否则仍是
     *  空的（不是 null）；能装下 JPanel 的组件类型（Component、Container、JComponent）给一个 JPanel；
     *  org.swelement.* 的具体类按「无参构造，否则最短公共构造加富默认值」递归合成。
     *  枚举、其余 JDK 类、未登记的接口和抽象类这里不管——合不出来一律返回 null，要不要沿用稀疏默认值
     *  由调用方经 {@link #richOrDefault} 决定。只在稀疏默认值被构造器拒绝之后才用（见
     *  {@link #instantiate}）。递归的终止靠两样：本层自身深度不超过 {@link #MAX_SAMPLE_DEPTH}，
     *  以及「正在合成中的类不再递归」的标记——回落到稀疏层时深度重新计数，挡住环的是后者。 */
    private static Object richArg(Type t, int depth, Set<Class<?>> building) {
        Class<?> raw = rawClass(t);
        if (raw == null) return null;   // 通配符、类型变量、泛型数组：类型信息已擦除
        if (raw == String.class) return "Sample";
        if (raw == int.class) return Integer.valueOf(1);
        if (raw == long.class) return Long.valueOf(1L);
        if (raw == double.class) return Double.valueOf(1d);
        if (raw == float.class) return Float.valueOf(1f);
        if (raw == short.class) return Short.valueOf((short) 1);
        if (raw == byte.class) return Byte.valueOf((byte) 1);
        if (raw == boolean.class) return Boolean.TRUE;
        if (raw == char.class) return Character.valueOf('A');
        if (raw.isEnum()) return raw.getEnumConstants()[0];
        if (raw.isArray()) {
            Object one = richOrDefault(raw.getComponentType(), raw.getComponentType(), depth + 1, building);
            Object arr = java.lang.reflect.Array.newInstance(raw.getComponentType(), one == null ? 0 : 1);
            if (one != null) java.lang.reflect.Array.set(arr, 0, one);
            return arr;
        }
        Type element = collectionElement(t);
        if (element != null) {
            List<Object> list = new ArrayList<Object>();   // 可变：组件在构造器里就地改列表的不在少数
            Object one = richOrDefault(element, rawClass(element), depth + 1, building);
            if (one != null) list.add(one);
            return list;
        }
        if (Component.class.isAssignableFrom(raw) && raw.isAssignableFrom(JPanel.class)) {
            return new JPanel();   // 能装下 JPanel 的组件类型；Object、Serializable 之类不在此列
        }
        return librarySample(raw, depth, building);
    }

    /** 富默认值；拿不到就沿用稀疏默认值——富默认值只补空、不减东西，稀疏层能给的它都给。
     *  erased 是这个位置的擦除类型；它为 null（通配符、类型变量当元素）时无从回落，返回 null。 */
    private static Object richOrDefault(Type t, Class<?> erased, int depth, Set<Class<?>> building) {
        Object v = richArg(t, depth, building);
        return v != null || erased == null ? v : defaultArg(erased, building);
    }

    /** List&lt;X&gt;、Collection&lt;X&gt; 的 X；别的类型（含不带类型实参的原始类型 List）返回 null。 */
    private static Type collectionElement(Type t) {
        if (!(t instanceof ParameterizedType)) return null;
        Type raw = ((ParameterizedType) t).getRawType();
        if (raw != List.class && raw != Collection.class) return null;
        return ((ParameterizedType) t).getActualTypeArguments()[0];
    }

    private static Class<?> rawClass(Type t) {
        if (t instanceof Class) return (Class<?>) t;
        if (t instanceof ParameterizedType) {
            Type raw = ((ParameterizedType) t).getRawType();
            return raw instanceof Class ? (Class<?>) raw : null;
        }
        return null;
    }

    /** org.swelement.* 的具体类：公共无参构造优先，否则最短公共构造加富默认值；合不出返回 null。 */
    private static Object librarySample(Class<?> raw, int depth, Set<Class<?>> building) {
        if (raw.isInterface() || Modifier.isAbstract(raw.getModifiers())
                || !raw.getName().startsWith("org.swelement.")) {
            return null;
        }
        if (depth > MAX_SAMPLE_DEPTH || !building.add(raw)) return null;
        try {
            try {
                return raw.getConstructor().newInstance();
            } catch (NoSuchMethodException noZeroArg) {
                Constructor<?> best = bestPublicConstructor(raw);
                if (best == null) return null;
                Type[] types = best.getGenericParameterTypes();
                Class<?>[] params = best.getParameterTypes();
                Object[] argv = new Object[types.length];
                for (int i = 0; i < argv.length; i++) {
                    argv[i] = richOrDefault(types[i], params[i], depth + 1, building);
                }
                try {
                    return best.newInstance(argv);
                } catch (Exception ctorThrew) {
                    return null;
                }
            }
        } catch (Exception e) {
            return null;
        } finally {
            building.remove(raw);
        }
    }
```

（`AstTable` 的两个列构造器收的是数组，不是可变参数。）

4c. Step 3 的 `selfReferencingLibraryClassDoesNotRecurseForever` 暴露了存量缺陷：稀疏层的 `sampleOf` 对
`Ring(String, Ring)` 直接 `StackOverflowError`。原因是它虽有深度上限，但采样失败后回落到 `defaultArg`，
而 `defaultArg` 调的是 `sampleOf(t, 0)`——从深度 0 重新开始，上限形同虚设。扫描全部产品类，没有一个类的
公共构造以自身类型作参数（现状下踩不到）；但稀疏层排在富层之前，它先溢出，富层的防环就永远轮不到。
补法：两层共用同一个「正在合成中」的标记，稀疏层的取值规则一行不动。把 `defaultArg` 和 `sampleOf` 改成：

```java
    private static Object defaultArg(Class<?> t) {
        return defaultArg(t, newBuildingSet());
    }

    /** building：正在采样中的库内类，见 {@link #sampleOf(Class, int, Set)}。 */
    private static Object defaultArg(Class<?> t, Set<Class<?>> building) {
        if (t == boolean.class) return Boolean.FALSE;
        if (t == int.class) return Integer.valueOf(0);
        if (t == long.class) return Long.valueOf(0L);
        if (t == double.class) return Double.valueOf(0d);
        if (t == float.class) return Float.valueOf(0f);
        if (t == short.class) return Short.valueOf((short) 0);
        if (t == byte.class) return Byte.valueOf((byte) 0);
        if (t == char.class) return Character.valueOf(' ');
        if (t == String.class) return "";
        if (t.isEnum()) return t.getEnumConstants()[0];
        try {
            Object s = sampleOf(t, 0, building);   // A3：库内类型采样（接口注册表 + 递归最短构造）
            if (s != null) return s;
        } catch (Exception ignore) { /* 采样失败回落 null（构造方按旧口径报错） */ }
        return null;
    }
```

`sampleOf` 保留两个参数的签名（`UiRenderTool.selfCheck` 调的就是它），方法体里与取值有关的行一行不动，
只改三处：数组分支和递归调用带上 `building`，库内具体类进入递归前 `if (!building.add(t)) return null;`，
整个递归包在 `try { … } catch (Exception e) { return null; } finally { building.remove(t); }` 里：

```java
    static Object sampleOf(Class<?> t, int depth) {
        return sampleOf(t, depth, newBuildingSet());
    }

    /** building 是当前正在采样的库内类。自引用的构造参数只靠深度上限挡不住：采样失败会回落到
     *  {@link #defaultArg}，而它从深度 0 重新开始（2026-12-08 实证 StackOverflowError），
     *  所以正在采样中的类不再递归。 */
    static Object sampleOf(Class<?> t, int depth, Set<Class<?>> building) {
        if (t == null || depth > MAX_SAMPLE_DEPTH) return null;
        // ① 库内接口注册表
        if (t == org.swelement.chart.ColorScale.class)
            return org.swelement.chart.LinearColorScale.blueGreenRed();
        // 跨参数一致性约束的类型走定向采样：HeatmapData 要求 values 严格 rows×cols，
        // 通用递归（空 List + 零长数组）无法满足——给最小 1×1 有效样本
        if (t == org.swelement.chart.HeatmapData.class)
            return new org.swelement.chart.HeatmapData(
                    java.util.Collections.singletonList("R1"),
                    java.util.Collections.singletonList("C1"),
                    new double[][] { { 0.5 } });
        // ② JDK 常用容器/日期
        if (t == java.util.List.class || t == java.util.Collection.class)
            return new java.util.ArrayList<Object>();
        if (t == java.util.Map.class) return new java.util.HashMap<Object, Object>();
        if (t == java.time.LocalDate.class) return java.time.LocalDate.now();
        if (t == javax.swing.JComponent.class) return new javax.swing.JPanel();
        // ③ 数组：优先单元素（varargs 构造多拒绝空数组），元素不可合成则零长
        if (t.isArray()) {
            Class<?> ct = t.getComponentType();
            Object one = sampleOf(ct, depth + 1, building);
            Object arr = java.lang.reflect.Array.newInstance(ct, one == null ? 0 : 1);
            if (one != null) java.lang.reflect.Array.set(arr, 0, one);
            return arr;
        }
        // 未注册接口/抽象类放弃（null——构造器按旧口径拒绝并给出自身消息）
        if (t.isInterface() || java.lang.reflect.Modifier.isAbstract(t.getModifiers())) return null;
        // 仅对库内具体类递归合成（JDK 类保持 null）
        if (!t.getName().startsWith("org.swelement.")) return null;
        if (!building.add(t)) return null;
        try {
            try {
                return t.getConstructor().newInstance();
            } catch (NoSuchMethodException noZeroArg) {
                Constructor<?> best = bestPublicConstructor(t);
                if (best == null) return null;
                Object[] argv = new Object[best.getParameterCount()];
                for (int i = 0; i < argv.length; i++) {
                    Class<?> pt = best.getParameterTypes()[i];
                    Object v = sampleOf(pt, depth + 1, building);
                    argv[i] = v != null ? v : defaultArg(pt, building);
                }
                try { return best.newInstance(argv); } catch (Exception ctorThrew) { return null; }
            }
        } catch (Exception e) {
            return null;
        } finally {
            building.remove(t);
        }
    }
```

javadoc 的最后一条由「深度上限 3 防自引用环」改成「深度上限 3、正在采样中的类不再递归」。

4d. 类首加三个常量（`MAX_SAMPLE_DEPTH` 供两层的深度判断共用；两个占位色给定向样本用），放在 `public final class UiRenderTool {` 之后、`main` 之前:

```java
    /** 库内类型递归合成的深度上限，稀疏层 {@link #sampleOf} 与富层 {@link #richArg} 各自适用。 */
    private static final int MAX_SAMPLE_DEPTH = 3;

    /** 占位图和占位幻灯片用的两种中性色（不取主题色：样本本身不该随主题变）。 */
    private static final Color PLACEHOLDER_BACKDROP = new Color(0xDCDFE6);
    private static final Color PLACEHOLDER_BLOCK = new Color(0x8F95B2);
```


- [ ] **Step 5: 编译进 `out/`，运行测试，确认通过**

Run:

```bash
"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -J-Dfile.encoding=UTF-8 -J-Dsun.stdout.encoding=UTF-8 -J-Dsun.stderr.encoding=UTF-8 -encoding UTF-8 -cp out -d out src/org/swelement/agent/UiRenderTool.java; echo "javac exit=$?"
python tmp-scratch/run-agent-test.py . test/java/org/swelement/agent/UiRenderToolTest.java org.swelement.agent.UiRenderToolTest; echo "exit=$?"
```

Expected: `javac exit=0`；`OK (9 tests)`，输出里没有 `[AstMessages]` 缺键告警。
（javac 加那三个 `-J-D` 是为了让它的中文诊断按 UTF-8 输出，不和脚本的 UTF-8 输出混在一起变成乱码。）

- [ ] **Step 6: 证明第一层的行为没变**

改动前后各录一份「工厂对全部产品类的结果」（一次性探针 `FactoryDiff`：对 `out/org/swelement` 下
ui、composite、chart、framework、core 五个包的每个类调用 `sampleOf` 和 `instantiate`，记下结果），
逐类比对。

Expected: `sampleOf` 的结果变化为零；`instantiate` 的结果只在 `BY_RICH_DEFAULTS` 和
`BY_DIRECTED_SAMPLE` 列出的类上变化（`AstSankey` 前后都能构造，差别在绘制那一步）。

- [ ] **Step 7: 命令行逐个渲染，确认进程正常退出**

Run: `python tmp-scratch/render-all.py . "D:/Program Files/code/swing-element-ui/tmp-scratch/render-out" "C:/Program Files/Java/jdk1.8.0_311/bin" <fqcn> …`，
把两组类名都传进去（输出目录必须在仓库之外）。

Expected: 全部 `ok:true`，没有超时，每个进程都在几秒内退出。

- [ ] **Step 8: 三份 JDK 上各跑一遍离屏冒烟和新测试**

Run（此时 `SKIP` 还没改，只是确认新工厂没有让已有的条目变红；最新的 JDK 8 是从清华镜像取来放在
主仓库的 `tmp-scratch/jdk8/` 下的 Temurin 8u514）:

```bash
for J in "/c/Program Files/Java/jdk1.8.0_311/bin" \
         "/d/Program Files/code/swing-element-ui/tmp-scratch/jdk8/extracted/jdk8u514-b01/bin" \
         "/c/Program Files/Java/jdk-26.0.2/bin"; do
  "$J/java.exe" -Dfile.encoding=UTF-8 -Djava.awt.headless=true -cp out org.swelement.agent.SmokeCheck .
done
for J in "/d/Program Files/code/swing-element-ui/tmp-scratch/jdk8/extracted/jdk8u514-b01/bin" "/c/Program Files/Java/jdk-26.0.2/bin"; do
  RUN_JDK_BIN="$J" python tmp-scratch/run-agent-test.py . test/java/org/swelement/agent/UiRenderToolTest.java org.swelement.agent.UiRenderToolTest
done
```

Expected: 每份 JDK 上都是 `SmokeCheck OK`、`failed=0`、`skipped=45`；新测试 `OK (9 tests)`。

- [ ] **Step 9: 变异检查**

Run: `python tmp-scratch/mutation-factory.py <仓库根>`（逐个把工厂改坏、跑本测试类、恢复）。

Expected: 每个真实变异至少让一个测试失败；输出 `sources restored byte for byte`。已知两个等价变异，行为不变、不算漏网：绕过无参构造的快速路径（`bestPublicConstructor` 本来就选参数最少的构造）；列表分支对合不出元素的列表返回 null（`richOrDefault` 会补成同样的空列表）。

---

### Task 2: `SmokeCheck.SKIP` 的口径

**Files:**
- Modify: `test/java/org/swelement/agent/UiRenderToolTest.java`（加一个测试方法和 import）
- Modify: `src/org/swelement/agent/SmokeCheck.java`

**Interfaces:**
- Consumes: 任务 1 的 `UiRenderTool.instantiate`
- Produces: `SmokeCheck.skipTable()`（包私有静态，返回 `Map<String, String>` 的只读视图）

- [ ] **Step 1: 写失败的测试**

在 `UiRenderToolTest` 里加 import `javax.swing.JComponent`（已 import）和测试方法（放在 `directedSamplesFeedClassesWhoseArgsConstrainEachOther` 之后）:

```java
    @Test
    public void skipTableOnlyHoldsEntriesTheFactoryCannotInstantiate() throws Exception {
        StringBuilder wrong = new StringBuilder();
        for (String fqcn : SmokeCheck.skipTable().keySet()) {
            Class<?> k = Class.forName(fqcn);
            boolean notComponent = !JComponent.class.isAssignableFrom(k);
            boolean noPublicConstructor = k.getConstructors().length == 0;
            if (!notComponent && !noPublicConstructor) wrong.append(fqcn).append('\n');
        }
        Assert.assertEquals("SKIP 只收不是组件的、或没有公共构造器的条目；构造参数合不出来应当补工厂",
                "", wrong.toString());
    }
```

- [ ] **Step 2: 加只读访问器，运行测试，确认失败**

在 `SmokeCheck` 的 `static` 块之后加:

```java
    /** {@link #SKIP} 的只读视图：JUnit 检查这张表的口径用。 */
    static java.util.Map<String, String> skipTable() {
        return java.util.Collections.unmodifiableMap(SKIP);
    }
```

Run: `"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -encoding UTF-8 -cp out -d out src/org/swelement/agent/SmokeCheck.java; python tmp-scratch/run-agent-test.py . test/java/org/swelement/agent/UiRenderToolTest.java org.swelement.agent.UiRenderToolTest`

Expected: `Tests run: 11, Failures: 1`，`skipTableOnlyHoldsEntriesTheFactoryCannotInstantiate` 的消息里逐行列出 32 个 `org.swelement.*` 类名。

- [ ] **Step 3: 删掉第三类**

`SmokeCheck.java`：删掉从注释行 `// —— 构造必选参数合不出：……` 到 `SKIP.put("org.swelement.ui.AstWatermark", …);` 的整段（32 条），并把 `SKIP` 的 javadoc 换成:

```java
    /**
     * 不参与冒烟的目录条目：fqcn → 原因。只收两类：本身不是 JComponent 的弹层封装类，和没有公共构造器
     * 的工具类。构造参数一律由反射工厂合成（定向样本 → 稀疏默认值 → 富默认值，见 UiRenderTool#instantiate）
     * ——合不出来先补工厂，不往这里加；JUnit 的 UiRenderToolTest 按这个口径检查本表。
     */
```

（按字节删，保持 CRLF：`python tmp-scratch/skip-drop.py src/org/swelement/agent/SmokeCheck.java`。）

Run:

```bash
"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -J-Dfile.encoding=UTF-8 -J-Dsun.stdout.encoding=UTF-8 -J-Dsun.stderr.encoding=UTF-8 -encoding UTF-8 -cp out -d out src/org/swelement/agent/SmokeCheck.java
python tmp-scratch/run-agent-test.py . test/java/org/swelement/agent/UiRenderToolTest.java org.swelement.agent.UiRenderToolTest
```

Expected: `OK (11 tests)`。

- [ ] **Step 4: 三份 JDK 上各跑一遍离屏冒烟**

Run（命令同任务 1 的 Step 8，此时 `SKIP` 已改）:

```bash
for J in "/c/Program Files/Java/jdk1.8.0_311/bin" \
         "/d/Program Files/code/swing-element-ui/tmp-scratch/jdk8/extracted/jdk8u514-b01/bin" \
         "/c/Program Files/Java/jdk-26.0.2/bin"; do
  "$J/java.exe" -Dfile.encoding=UTF-8 -Djava.awt.headless=true -cp out org.swelement.agent.SmokeCheck .
done
```

Expected: 每份都是 `SmokeCheck OK`，`failed=0`，`skipped=13`。

---

### Task 3: 文档、门禁与提交

**Files:**
- Modify: `docs/deep-dive/agent-architecture.md`（LF）§4
- Modify: `docs/tutorial/12-faq.md`（CRLF）第 47 行
- Modify: `docs/tutorial/13-agent-programming.md`（LF）第 52 行
- Modify: `CHANGELOG.md`（CRLF）`[未发布]` 段首
- Modify: `docs/decision-log.md`（CRLF）文末
- Regenerate: `docs/offline.html`

- [ ] **Step 1: 改剖析文档 §4**

把 `## 4. 反射工厂的采样合成（A3）` 整节（到 `## 5. 主题注入通道` 之前）换成:

````markdown
## 4. 反射工厂的构造参数合成

L1 `render` 和离屏冒烟 `SmokeCheck` 共用 `UiRenderTool.instantiate`。组件没有公共无参构造时，
取参数最少的公共构造，按下面的顺序合成实参，前一步成了就不再往下走：

```
① 定向样本（工厂里为登记过的类手写的有效实参）
  > ② 稀疏默认值（false / 0 / "" / 首个枚举常量 / 库内类型采样 / null）
  > ③ 富默认值（"Sample" / 1 / true / 含一个元素的数组与列表 / 库内类型递归）
```

- **稀疏默认值**是第一层，库内类型走 `sampleOf`：接口注册表（`ColorScale` →
  `LinearColorScale.blueGreenRed()`）、跨参数一致性的定向样本（`HeatmapData` 1×1）、数组单元素
  （varargs 构造多拒绝空数组）、具体类无参构造优先、否则递归最短构造（深度上限 3 防环）。
- **富默认值**只在构造器拒绝稀疏值之后才试：标题非空、数量为 1、开关为 true、列表和数组含一个按同样
  规则合成的元素。凡是稀疏值能构造成功的组件走不到这一层，行为不变。
- **定向样本**给参数之间有约束的组件用：`AstBulletChart`、`AstGauge`（`min < max`）、`AstCarousel`
  （带绘制行为的接口）、`AstImage`（JDK 的 `Image`）、`AstTable`、`AstTreemap`，以及空数据能构造、
  绘制才报错的 `AstSankey`。新组件的构造参数合不出来时在这里补一条，不往 `SmokeCheck.SKIP` 里加
  （JUnit 的 `UiRenderToolTest` 按这个口径检查那张表）。

三步都被拒时，报的是构造器针对稀疏默认值给出的校验消息——富默认值是尽力而为，它的失败原因对
调用方没有诊断价值。

**教训**：通用递归无法满足跨参数约束（`HeatmapData` 要求 values 严格 rows×cols，`BulletRow` 要求
`min < max`）——这类约束要么按类型登记样本，要么按组件登记定向样本。要看真实数据的样子用 L3 的
`example`，反射工厂给的只是「能构造、能绘制」的最小数据。
````

- [ ] **Step 2: 改 FAQ 与教程**

`docs/tutorial/12-faq.md` 第 47 行换成:

```markdown
- **新用法**：`render(target="calendarheatmap")` 直接可渲染。2026-12-08 起稀疏默认值被拒后工厂还会试富默认值和定向样本，组件目录里凡是有公共构造器的组件都能直接 `render`，包括此前只能走 `example` 的 varargs 组件（如 `render(target="anchor")`、`render(target="tour")`）；要看真实数据的样子仍用 `example`
```

`docs/tutorial/13-agent-programming.md` 第 52 行换成:

```bash
# L3：渲染 Showcase 真实示例面板（业务级排版：真实数据、整页示例）
```

- [ ] **Step 3: CHANGELOG 与决策日志**

`CHANGELOG.md` 的 `## [未发布]` 下、现有第一条之前插入:

```markdown
- **feat(agent): 反射工厂能构造目录里所有带公共构造器的组件，离屏冒烟随之覆盖它们**——`UiRenderTool`
  此前只会合成空串、0、null 这类稀疏默认值，带「标题非空」「列数至少为 1」「min < max」校验的组件一律
  被构造器拒绝，只能登记在 `SmokeCheck` 的 `SKIP` 里不参与冒烟。现在稀疏默认值被拒后再试富默认值
  （`Sample`、1、true、含一个元素的数组与列表），并为参数之间有约束的七个组件登记了定向样本。
  `SKIP` 里的这一类全部删掉，门禁的离屏冒烟和 CI 的各个 JDK 上都多覆盖了这些组件；MCP 与命令行的
  `render` 对它们从报错变成可用。三步都被拒时报的仍是构造器自己的校验消息。顺带修掉一个潜在缺陷：
  稀疏层遇到「构造参数是自身类型、且拒绝空值」的库内类会无限递归（深度上限被回落重置），现在两层
  共用一道防环；对现有的全部产品类逐个比对，稀疏层的结果没有任何变化。新增 JUnit 检查
  `UiRenderToolTest`。
```

`docs/decision-log.md` 文末追加:

```markdown

**反射工厂的构造参数合成（2026-12-08）**：离屏冒烟此前把 32 个目录条目登记在 `SmokeCheck.SKIP` 里，
理由是「构造必选参数合不出，工具限制，非组件缺陷」——但正是这些带校验的组件最需要在多个 JDK、多个
主题下绘制一遍；MCP 和命令行的 `render` 对它们同样报错。工厂只会在无参构造缺失时给稀疏默认值
（空串、0、null），构造器要求非空标题、列数至少为 1、`min < max`、至少一个节点时一律被拒。
处理：稀疏默认值被拒后再试富默认值（最小的非空值，按泛型参数类型取，库内类型递归合成、深度上限 3）；
参数之间有约束的七个组件登记定向样本。取舍三条。其一，稀疏层的取值规则不变——`UiRenderTool.selfCheck`
是门禁项，钉着 `sampleOf` 的若干行为，富默认值另起一个函数。其二，定向样本排在稀疏默认值之前：
`AstSankey` 用空数据能构造、要到绘制才失败，排在后面永远轮不到它。其三，三步都被拒时抛稀疏那一层的
异常——富默认值失败的原因（某个参数的类型合不出来）对调用方没有诊断价值，构造器自己的校验消息才有。
写测试时发现一个潜在缺陷：稀疏层的 `sampleOf` 有深度上限，但采样失败回落到 `defaultArg` 会从深度 0
重新开始，上限形同虚设——构造参数是自身类型且拒绝空值的库内类会让它 `StackOverflowError`。扫描全部
产品类，没有一个类的公共构造以自身类型作参数，所以现状下踩不到；但富默认值层排在稀疏层之后，不补
这道防环它就永远轮不到。补法是两层共用一个「正在合成中的类不再递归」的标记，`sampleOf` 的取值规则
不动。验证：改动前后对全部产品类各录一份工厂的结果逐个比对，`sampleOf` 的结果变化为零，`instantiate`
的结果只在预期的目录条目上变化；这些条目全部通过冒烟练习，命令行逐个 `render` 正常退出；本机两份
JDK 8 和 JDK 26 上离屏冒烟全绿，其余 JDK 与平台由 CI 覆盖。`SKIP` 的口径随之收紧为两类：不是
`JComponent` 的、没有公共构造器的；JUnit 的 `UiRenderToolTest` 按此检查这张表，今后合不出构造参数
先补工厂。设计文档 `docs/superpowers/specs/2026-12-08-reflection-factory-sampling-design.md`。
```

- [ ] **Step 4: 重新生成离线文档，核对换行符**

Run: `python docs/generate-offline.py; echo "exit=$?"`，再用 Python 按字节核对本任务改过的每个文件仍是原来的换行符（CRLF 的仍是纯 CRLF，LF 的仍是纯 LF）。

- [ ] **Step 5: 全量门禁**

Run（后台，串行）:

```bash
cmd //c build.bat > tmp-scratch/build-factory.log 2>&1; echo "build exit=$?" >> tmp-scratch/build-factory.log
python tools/run-checks.py > tmp-scratch/gate-factory.log 2>&1; echo "gate exit=$?" >> tmp-scratch/gate-factory.log
python tools/run-checks.py --junit > tmp-scratch/junit-factory.log 2>&1; echo "junit exit=$?" >> tmp-scratch/junit-factory.log
cmd //c run-tests.bat > tmp-scratch/runtests-factory.log 2>&1; echo "run-tests exit=$?" >> tmp-scratch/runtests-factory.log
```

Expected: `build exit=0`、`ALL N CHECKS PASSED`（N 以输出为准）、`JUnit: OK (N tests)`、`ALL JUNIT TESTS PASSED`，四个 `exit=0`。

- [ ] **Step 6: 提交**

```bash
git add src/org/swelement/agent/UiRenderTool.java src/org/swelement/agent/SmokeCheck.java test/java/org/swelement/agent/UiRenderToolTest.java docs/superpowers/specs/2026-12-08-reflection-factory-sampling-design.md docs/superpowers/plans/2026-12-08-reflection-factory-sampling-plan.md docs/deep-dive/agent-architecture.md docs/tutorial/12-faq.md docs/tutorial/13-agent-programming.md CHANGELOG.md docs/decision-log.md docs/offline.html
git commit -F tmp-scratch/commit-factory.txt
```

提交说明见 `tmp-scratch/commit-factory.txt`（`feat(agent): 反射工厂能构造目录里所有带公共构造器的组件，离屏冒烟随之覆盖它们`）。不推送。

## 执行记录（2026-12-08）

两阶段审查（对照设计查正确性、查代码质量）都没有阻塞项。审查之后改了这些，上面的代码块已换成最终代码：

- `SmokeCheck.SKIP` 的 javadoc 里把合成顺序写反了（写成「稀疏 → 富 → 定向」），已改正。
- 顶层参数走富默认值拿到 null 时没有沿用稀疏默认值（嵌套的库内类型那里有），泛型数组这类参数因此被构造器
  拒绝。回落逻辑原本散在三处、互相遮蔽，收敛成一个 `richOrDefault`，四个调用点（顶层参数、嵌套库内类型的
  参数、数组元素、列表元素）共用；探针 `Item` 加了一个 `Map` 参数钉住嵌套那一处。
- 「给 JPanel」的判定过宽，`Object`、`Serializable` 也会匹配上；收紧为「组件类型且能装下 JPanel」。
  `GapProbe` 加了 `Object`、`Component`、`List<String>[]` 三个参数钉住这三条边界。
- 深度上限提成常量 `MAX_SAMPLE_DEPTH`，两个占位色挪到类首，`building()` 改名 `newBuildingSet()`
  （它每次返回新集合，读起来不该像取共享状态），探针的静态记录改在 `@Before` 里统一清零，
  `instantiate` 的 javadoc 补一句「走到富默认值时构造器已经跑过一遍」，MCP README 的 `render` 一行同步。
- 最终的变异检查：16 个真实变异全部被抓住，另有 2 个等价变异。改动前后对全部产品类各录一份工厂的结果
  逐个比对，`sampleOf` 的结果变化为零，`instantiate` 只在预期的目录条目上变化。
