package org.swelement.framework;

import java.io.File;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.Assert;
import org.junit.Test;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.AstButton;

/**
 * 基类的孤儿监听器检查（2026-12-08）：{@link AstAbstractComponent} 的构造器先向主题、语言两个进程级
 * 注册表登记自己，再跑子类构造体。子类构造体因参数校验抛出时，构造了一半的对象曾经留在注册表里
 * （弱引用，到被回收为止一直在接收广播）。现在构造器里的校验失败经
 * {@link AstAbstractComponent#failConstruction(String)} 抛出，对象当场出表。
 * 设计文档：docs/superpowers/specs/2026-12-08-construction-failure-leaves-no-listener-design.md。
 * <p>
 * 两个测试：一个最小的复现，按同一性查表钉住单次行为；一个普查，把每个后代类的每个带参公共构造器
 * 拿坏实参真调一遍。后代类是从编译产物里枚举出来的（含内部类），不依赖组件目录，也不依赖工作目录。
 * 普查在 EDT 上构造，和真实用法一致；不断言像素，不开窗口。
 */
public class AstAbstractComponentTest {

    /** 整组放坏时用的坏值种数，取值见 {@link #hostileValue}。 */
    private static final int KINDS = 3;
    /** 坏值的说明：前 {@link #KINDS} 种任何类型都有，后两种只有字符串才有、只在逐个放坏时用。 */
    private static final String[] KIND_NAMES = { "null 或零值", "空值", "无效值", "超长字符串", "ASCII 之外的字符串" };
    /** 逐条列出泄漏的上限：报错信息够定位就行，不把成百行塞进断言消息。 */
    private static final int REPORT_LIMIT = 40;
    private static final long CALL_TIMEOUT_MS = 15000;
    private static final String BASELINE = "整组实参取基准值";
    /** 逐个参数放坏的说明前缀；普查靠它认出这类组合。 */
    private static final String PER_ARGUMENT = "第 ";
    /** 「超长字符串」坏值的长度。 */
    private static final int LONG_TEXT_LENGTH = 4000;

    /** 最小复现：基类登记了监听，子类构造体抛出。前后各配一个对照，按同一性查表，不受回收影响。 */
    @Test
    public void rejectedConstructionUnregistersBothListeners() throws Exception {
        Rejecting ok = new Rejecting("ok");
        Assert.assertTrue("对照：构造成功的组件登记在主题表里", inRegistry(ThemeManager.class, "listeners", ok));
        Assert.assertTrue("对照：构造成功的组件登记在语言表里", inRegistry(AstMessages.class, "localeListeners", ok));
        ok.dispose();
        Assert.assertFalse("对照：dispose 之后出表", inRegistry(ThemeManager.class, "listeners", ok)
                || inRegistry(AstMessages.class, "localeListeners", ok));
        try {
            new Rejecting("");
            Assert.fail("空标题应当被拒绝");
        } catch (IllegalArgumentException e) {
            Assert.assertEquals("title must not be empty", e.getMessage());
        }
        AstAbstractComponent failed = Rejecting.lastAttempt;
        Assert.assertNotNull("探针没有记下构造到一半的对象", failed);
        try {
            Assert.assertFalse("构造失败的对象不得留在主题表里", inRegistry(ThemeManager.class, "listeners", failed));
            Assert.assertFalse("构造失败的对象不得留在语言表里",
                    inRegistry(AstMessages.class, "localeListeners", failed));
        } finally {
            Rejecting.lastAttempt = null;
        }
    }

    @Test
    public void noDescendantConstructorLeaksAListener() throws Exception {
        List<Class<?>> descendants = descendants();
        Assert.assertTrue("枚举应当覆盖到 ui 和 composite 两层的后代类", descendants.contains(AstButton.class));
        StringBuilder leaked = new StringBuilder();
        int calls = 0;
        int threw = 0;
        int leaks = 0;
        census:
        for (Class<?> k : descendants) {
            for (Constructor<?> c : k.getConstructors()) {
                if (c.getParameterCount() == 0) continue;   // 无参构造没有坏实参可言
                boolean baselineRejected = false;
                for (Object[] attempt : argumentSets(c)) {
                    String label = (String) attempt[0];
                    if (baselineRejected && label.startsWith(PER_ARGUMENT)) break;   // 基准值本身被拒，逐个放坏没有基准
                    Object[] args = (Object[]) attempt[1];
                    Set<Object> before = registeredNow();
                    Object outcome = constructOnEdt(c, args);
                    calls++;
                    if (outcome == null) continue;          // 构造成功，已在 EDT 上 dispose
                    if (outcome instanceof TimedOut) {
                        leaked.append(outcome).append('\n');
                        leaks++;
                        break census;
                    }
                    if (outcome instanceof DisposeFailed) {
                        // 构造成功、销毁却抛了：既不是泄漏，也不算「这个构造器会拒绝实参」，单独报出来
                        throw new AssertionError(c + "，" + label + "：构造成功但 dispose 抛异常",
                                ((DisposeFailed) outcome).cause);
                    }
                    threw++;   // 到这里 outcome 是构造器抛出的异常（已展到根因）
                    baselineRejected |= BASELINE.equals(label);
                    for (Object o : registeredNow()) {
                        // 只认「被构造的那个类」的新对象：构造器在校验之前先建好的子组件是成品，无害
                        if (!before.contains(o) && c.getDeclaringClass().isInstance(o)) {
                            leaks++;
                            if (leaks <= REPORT_LIMIT) {
                                leaked.append(c).append("，").append(label).append("，抛出 ").append(outcome)
                                        .append('\n');
                            }
                        }
                    }
                }
            }
        }
        Assert.assertEquals("构造失败的组件不得留在主题、语言注册表里，共 " + leaks + " 处：\n", "", leaked.toString());
        Assert.assertTrue("普查没有触发任何构造器抛出（调用 " + calls + " 次），等于什么都没查", threw > 0);
    }

    /**
     * 一个带参构造器的全部实参组合，每项是 {说明, 实参数组}：先整组取基准值，再三组整组都坏，
     * 最后逐个参数单独放坏、其余取基准值（字符串参数另加超长、非 ASCII 两种）——整组都坏时第一个校验就抛了，
     * 后面的参数根本没被检验到。
     */
    private static List<Object[]> argumentSets(Constructor<?> c) {
        Class<?>[] types = c.getParameterTypes();
        Type[] generic = c.getGenericParameterTypes();
        List<Object[]> out = new ArrayList<Object[]>();
        Object[] baseline = new Object[types.length];
        for (int i = 0; i < types.length; i++) baseline[i] = benignValue(generic[i], types[i]);
        out.add(new Object[] { BASELINE, baseline });
        for (int kind = 0; kind < KINDS; kind++) {
            Object[] args = new Object[types.length];
            for (int i = 0; i < types.length; i++) args[i] = hostileValue(types[i], kind);
            out.add(new Object[] { "整组实参都是" + KIND_NAMES[kind], args });
        }
        for (int i = 0; i < types.length; i++) {
            for (int kind = 0; kind < KIND_NAMES.length; kind++) {
                Object bad = hostileValue(types[i], kind);
                // 这个类型造不出别的坏值；超长、非 ASCII 两种只对字符串参数有意义
                if (Objects.equals(bad, baseline[i]) || (kind >= KINDS && types[i] != String.class)) continue;
                Object[] args = baseline.clone();
                args[i] = bad;
                out.add(new Object[] { PER_ARGUMENT + (i + 1) + " 个参数取" + KIND_NAMES[kind] + "，其余取基准值", args });
            }
        }
        return out;
    }

    /** 在 EDT 上调用构造器。成功则当场在 EDT 上 dispose 并返回 null；否则返回它抛出的异常（已展到根因），
     *  或者一个 {@link DisposeFailed}（构造成功、dispose 抛了）。
     *  调用方另起一个线程等着：EDT 卡住时测试不会跟着卡死，而是拿到一个 {@link TimedOut}。 */
    private static Object constructOnEdt(final Constructor<?> c, final Object[] args) throws Exception {
        final AtomicReference<Object> outcome = new AtomicReference<Object>();
        Thread caller = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    SwingUtilities.invokeAndWait(new Runnable() {
                        @Override public void run() {
                            AstAbstractComponent made = null;
                            try {
                                made = (AstAbstractComponent) c.newInstance(args);
                            } catch (Throwable t) {
                                outcome.set(root(t));
                            }
                            if (made != null) {
                                try {
                                    made.dispose();   // 放在构造的 try 之外：销毁失败不算构造失败
                                } catch (Throwable t) {
                                    outcome.set(new DisposeFailed(t));
                                }
                            }
                        }
                    });
                } catch (InvocationTargetException e) {
                    outcome.set(root(e));
                } catch (Exception e) {
                    outcome.set(e);
                }
            }
        }, "constructor-census");
        caller.setDaemon(true);
        caller.start();
        caller.join(CALL_TIMEOUT_MS);
        if (caller.isAlive()) return new TimedOut(c);
        return outcome.get();
    }

    /** 等到超时也没返回，EDT 多半被构造器卡住了。单独一个类型，不靠字符串去认。 */
    private static final class TimedOut {
        final Constructor<?> constructor;

        TimedOut(Constructor<?> constructor) { this.constructor = constructor; }

        @Override public String toString() {
            return "构造器超时：" + constructor + " 在 " + CALL_TIMEOUT_MS + " 毫秒内没有返回";
        }
    }

    /** 构造成功、dispose 却抛了。 */
    private static final class DisposeFailed {
        final Throwable cause;

        DisposeFailed(Throwable cause) { this.cause = cause; }
    }

    private static Throwable root(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null && c.getCause() != c) c = c.getCause();
        return c;
    }

    /** 基准值：引用类型尽量给一个正常的小值，基本类型给 1；造不出来的引用类型给 null。 */
    private static Object benignValue(Type g, Class<?> t) {
        if (t == int.class) return Integer.valueOf(1);
        if (t == long.class) return Long.valueOf(1L);
        if (t == double.class) return Double.valueOf(1d);
        if (t == float.class) return Float.valueOf(1f);
        if (t == short.class) return Short.valueOf((short) 1);
        if (t == byte.class) return Byte.valueOf((byte) 1);
        if (t == char.class) return Character.valueOf('a');
        if (t == boolean.class) return Boolean.TRUE;
        if (t == String.class) return "x";
        if (t.isEnum()) return t.getEnumConstants()[0];
        if (t.isArray()) {
            Object one = Array.newInstance(t.getComponentType(), 1);
            Array.set(one, 0, benignValue(null, t.getComponentType()));
            return one;
        }
        if (Collection.class.isAssignableFrom(t)) {
            List<Object> list = new ArrayList<Object>();
            Class<?> element = elementType(g);
            if (element != null) list.add(benignValue(null, element));
            return list;
        }
        if (Map.class.isAssignableFrom(t)) return new HashMap<Object, Object>();
        return null;
    }

    /** 第 kind 种坏值：0 为 null 或零值；1 为空值（空串、空数组、空列表）；2 为明显无效（空白、负数、含 null）；
     *  3、4 只有字符串参数用：超长、ASCII 之外的字符。 */
    private static Object hostileValue(Class<?> t, int kind) {
        boolean invalid = kind == 2;
        if (kind == 3) {
            StringBuilder longText = new StringBuilder(LONG_TEXT_LENGTH);
            for (int i = 0; i < LONG_TEXT_LENGTH; i++) longText.append('x');
            return longText.toString();
        }
        if (kind == 4) return "中文文本";
        if (t == int.class) return Integer.valueOf(kind == 1 ? Integer.MIN_VALUE : invalid ? -1 : 0);
        if (t == long.class) return Long.valueOf(kind == 1 ? Long.MIN_VALUE : invalid ? -1L : 0L);
        if (t == double.class) return Double.valueOf(kind == 1 ? Double.NaN : invalid ? -1d : 0d);
        if (t == float.class) return Float.valueOf(kind == 1 ? Float.NaN : invalid ? -1f : 0f);
        if (t == short.class) return Short.valueOf((short) (kind == 1 ? Short.MIN_VALUE : invalid ? -1 : 0));
        if (t == byte.class) return Byte.valueOf((byte) (kind == 1 ? Byte.MIN_VALUE : invalid ? -1 : 0));
        if (t == char.class) return Character.valueOf(kind == 0 ? '\0' : ' ');
        if (t == boolean.class) return Boolean.valueOf(invalid);
        if (kind == 0) return null;                                     // 其余引用类型：null
        if (t == String.class) return invalid ? " " : "";
        if (t.isEnum()) return t.getEnumConstants()[t.getEnumConstants().length - 1];
        if (t.isArray()) {
            if (!invalid) return Array.newInstance(t.getComponentType(), 0);
            Object one = Array.newInstance(t.getComponentType(), 1);
            Array.set(one, 0, hostileValue(t.getComponentType(), 0));   // 一个 null 元素
            return one;
        }
        if (Collection.class.isAssignableFrom(t)) {
            return invalid ? new ArrayList<Object>(Collections.<Object>singletonList(null))
                    : new ArrayList<Object>();
        }
        if (Map.class.isAssignableFrom(t)) return invalid ? null : new HashMap<Object, Object>();
        return null;
    }

    /** Collection 泛型参数里的元素类型；写的是通配符或原始类型时返回 null。 */
    private static Class<?> elementType(Type g) {
        if (g instanceof ParameterizedType) {
            Type[] args = ((ParameterizedType) g).getActualTypeArguments();
            return args.length == 1 && args[0] instanceof Class ? (Class<?>) args[0] : null;
        }
        return null;
    }

    /** 编译产物里 org.swelement 下各个包的全部类（含内部类）中 AstAbstractComponent 的具体后代，按类名排序。
     *  包是列目录列出来的，不是写死的名单：以后多一个装组件的包，普查自动跟上。
     *  枚举时顺手完成类初始化：静态初始化块里若有一次性的全局登记，不会算到后面某个构造器头上。 */
    private static List<Class<?>> descendants() throws Exception {
        File home = new File(AstAbstractComponent.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        File[] packages = new File(home, "org/swelement").listFiles();
        Assert.assertNotNull("编译产物不是目录，列不出包：" + home, packages);
        List<Class<?>> out = new ArrayList<Class<?>>();
        for (File dir : packages) {
            if (dir.isDirectory()) collect(dir, "org.swelement." + dir.getName(), out);
        }
        Collections.sort(out, new Comparator<Class<?>>() {
            @Override public int compare(Class<?> a, Class<?> b) { return a.getName().compareTo(b.getName()); }
        });
        return out;
    }

    private static void collect(File dir, String pkg, List<Class<?>> out) {
        File[] files = dir.listFiles();
        if (files == null) return;                                     // 没有这个包
        ClassLoader loader = AstAbstractComponent.class.getClassLoader();
        for (File f : files) {
            if (f.isDirectory()) {
                collect(f, pkg + "." + f.getName(), out);
            } else if (f.getName().endsWith(".class")) {
                String name = pkg + "." + f.getName().substring(0, f.getName().length() - ".class".length());
                try {
                    Class<?> k = Class.forName(name, false, loader);
                    if (!AstAbstractComponent.class.isAssignableFrom(k) || Modifier.isAbstract(k.getModifiers())) {
                        continue;
                    }
                    Class.forName(name, true, loader);
                    out.add(k);
                } catch (Throwable t) {
                    throw new AssertionError("枚举后代类时加载或初始化失败：" + name, t);
                }
            }
        }
    }

    /** 两张注册表里此刻的全部活监听器，合成一个按同一性比较的集合。 */
    private static Set<Object> registeredNow() throws Exception {
        Set<Object> out = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        out.addAll(members(ThemeManager.class, "listeners"));
        out.addAll(members(AstMessages.class, "localeListeners"));
        return out;
    }

    private static boolean inRegistry(Class<?> owner, String field, Object listener) throws Exception {
        Field f = owner.getDeclaredField(field);
        f.setAccessible(true);
        Object registry = f.get(null);
        return Boolean.TRUE.equals(registry.getClass().getMethod("contains", Object.class).invoke(registry, listener));
    }

    @SuppressWarnings("unchecked")
    private static List<Object> members(Class<?> owner, String field) throws Exception {
        Field f = owner.getDeclaredField(field);
        f.setAccessible(true);
        Object registry = f.get(null);
        return (List<Object>) registry.getClass().getMethod("snapshot").invoke(registry);
    }

    /** 最小复现：基类登记了监听，子类构造体因校验抛出。 */
    public static final class Rejecting extends AstAbstractComponent {
        /** 最近一次构造到一半的对象，强引用——半成品不会被回收，查表结果不受 GC 影响。 */
        static AstAbstractComponent lastAttempt;

        public Rejecting(String title) {
            lastAttempt = this;
            if (title == null || title.isEmpty()) throw failConstruction("title must not be empty");
        }

        @Override protected void selfCheck() { }
    }
}
