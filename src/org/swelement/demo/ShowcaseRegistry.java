package org.swelement.demo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.JComponent;

/**
 * Showcase 示例注册表（agent-ready P1 Task 5 自 {@link ComponentShowcase} 抽取）：
 * 「分类 → 条目列表」的集中存储与访问器——原 package-private 存储外移为公开工具类，
 * 供 Showcase 导航/概览/详情页与 agent 工具链（UiRenderTool {@code --example}）共用。
 *
 * <p>存储与语义与抽取前逐字一致：{@code LinkedHashMap<分类, List<ExampleEntry>>}
 * 保持注册（插入）顺序；name 为唯一导航键（组件类名）；
 * {@link #reg} 同步维护「name → 分类」反查表；{@link #clear} 幂等清场
 * （selfCheck 锁定 locale 后重建前调用，防条目翻倍）。
 *
 * <p>线程模型：与 Swing 一致——注册/清场发生在类装载或 EDT 自检期，
 * 查询可任意线程；与抽取前（ComponentShowcase 内私有静态表）完全相同，不加锁。
 */
public final class ShowcaseRegistry {

    /**
     * 示例条目：组件类名 + 中文显示名 + 搜索关键词 + 示例面板工厂（+ 可选示例代码片段）。
     * （原 ComponentShowcase.Entry package-private 类公开化并补 category 字段。）
     */
    public static final class ExampleEntry {
        /** 所属分类键（demo.category.*，reg 时定格）。 */
        public final String category;
        /** 组件类名（导航键，必须唯一）。 */
        public final String name;
        /** 菜单/概览/详情页显示的本地化名（demo.component.*：zh「按钮」/ en「Button」…）。 */
        public final String displayName;
        /** 搜索关键词（空格分隔，匹配时不区分大小写）。 */
        public final String keywords;
        /** 示例面板工厂：真实实例化该组件并排布核心状态。 */
        public final Supplier<JComponent> factory;
        /**
         * 示例代码片段（demo 收敛 T3）：8-20 行与页面内容一致的真实 API 用法，
         * 「示例代码」按钮弹出查看。null = 非试点组件暂不配；
         * {@link SampleCodeCheck} 挂 build 校验其类型/方法签名不漂移。
         */
        public final String codeSample;

        ExampleEntry(String category, String name, String displayName, String keywords,
                     Supplier<JComponent> factory, String codeSample) {
            this.category = category;
            this.name = name;
            this.displayName = displayName;
            this.keywords = keywords;
            this.factory = factory;
            this.codeSample = codeSample;
        }
    }

    /** 注册表：分类 → 条目列表（LinkedHashMap 保持插入顺序）。 */
    private static final LinkedHashMap<String, List<ExampleEntry>> REGISTRY =
            new LinkedHashMap<String, List<ExampleEntry>>();
    /** 组件名 → 所属分类（reg() 时同步维护，供详情页面包屑文案）。 */
    private static final Map<String, String> ENTRY_CATEGORY = new LinkedHashMap<String, String>();

    private ShowcaseRegistry() { }

    /** 取/建分类桶。 */
    private static List<ExampleEntry> cat(String category) {
        List<ExampleEntry> l = REGISTRY.get(category);
        if (l == null) {
            l = new ArrayList<ExampleEntry>();
            REGISTRY.put(category, l);
        }
        return l;
    }

    /** 注册一条示例（name = 类名导航键；displayName = 菜单/概览显示的中文名；无示例代码片段）。 */
    public static void reg(String category, String name, String displayName, String keywords,
                           Supplier<JComponent> factory) {
        reg(category, name, displayName, keywords, factory, null);
    }

    /** 注册一条带示例代码片段的示例（试点组件，T3）。 */
    public static void reg(String category, String name, String displayName, String keywords,
                           Supplier<JComponent> factory, String codeSample) {
        cat(category).add(new ExampleEntry(category, name, displayName, keywords, factory, codeSample));
        ENTRY_CATEGORY.put(name, category);
    }

    /** 全部条目（跨分类扁平、按注册顺序；返回新列表，调用方可安全迭代）。 */
    public static List<ExampleEntry> all() {
        List<ExampleEntry> all = new ArrayList<ExampleEntry>();
        for (List<ExampleEntry> l : REGISTRY.values()) all.addAll(l);
        return all;
    }

    /** 注册表条目总数。 */
    public static int total() { return all().size(); }

    /** 按组件名查找示例条目；未找到返回 null。 */
    public static ExampleEntry byName(String name) {
        for (ExampleEntry e : all()) if (e.name.equals(name)) return e;
        return null;
    }

    /** 全部分类键（按注册顺序；返回新列表）。 */
    public static List<String> categories() {
        return new ArrayList<String>(REGISTRY.keySet());
    }

    /** 按分类取条目列表（副本，调用方可安全迭代/过滤；未注册分类返回空列表）。 */
    public static List<ExampleEntry> byCategory(String category) {
        List<ExampleEntry> l = REGISTRY.get(category);
        return l == null ? new ArrayList<ExampleEntry>() : new ArrayList<ExampleEntry>(l);
    }

    /** 组件名 → 所属分类键；未注册返回 null。 */
    public static String categoryOf(String name) {
        return ENTRY_CATEGORY.get(name);
    }

    /** 分类数（菜单父项计数用）。 */
    public static int categoryCount() {
        return REGISTRY.size();
    }

    /** 幂等清场：清空全部条目与分类（selfCheck 锁定 locale 后重建前调用，防条目翻倍）。 */
    public static void clear() {
        REGISTRY.clear();
        ENTRY_CATEGORY.clear();
    }
}
