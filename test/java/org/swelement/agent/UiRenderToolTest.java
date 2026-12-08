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
