package org.swelement.core.theme;

import org.swelement.core.ElementTheme;

import java.awt.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/**
 * 品牌主题定制（U1/W3-1 · spec 2026-10-26-w3-batch）：以任一基座主题为底、仅覆写品牌主色，
 * 主色派生族按公式重算——「5 分钟换品牌色」的工具链入口。
 *
 * <pre>
 * Theme brand = BrandTheme.overlay(ThemeManager.getCurrent())
 *         .primary(new Color(0x1E, 0x6F, 0xFF))
 *         .build();                          // build 即注册（同名 put 覆盖，重品牌热替换）
 * ThemeManager.setCurrent(brand.getName());  // 切换广播，ThemeTransition 动画白得
 * </pre>
 *
 * <p>派生族重算口径（spec §决策）：</p>
 * <ul>
 *   <li><b>dark 基座</b>：接口默认公式本就虚调用 {@code getPrimary()}（α18 淡染 / α60 合成描边 /
 *       ensureContrast 深文字）——覆写主色即自动重算，零额外覆写；</li>
 *   <li><b>light 基座</b>：默认公式是 #409EFF 的历史字面值（品牌色下失义），改为公式派生——
 *       fillTint = α26 主色对 fillBlank 合成（对 #409EFF/白底 ≈ #ECF5FF 历史值）、
 *       borderTint = α76 合成（≈ #C6E2FF）、textDeep = ensureContrast(主色, fillBlank, 4.5)
 *       （AA 由构造保证——原方案"构建期校验"收敛为"派生即合规"）；</li>
 *   <li>link/linkHover/focusRing 走接口默认的虚委托，随上述覆写自动联动。</li>
 * </ul>
 *
 * <p>序列化：properties 文件（键 theme.base/theme.primary/theme.name；零依赖不引 JSON 库），
 * {@link #exportTheme}/{@link #importTheme} 往返。</p>
 */
public final class BrandTheme {
    /** 注册名前缀（默认名 = 前缀 + 主色十六进制 + 基座后缀）。 */
    public static final String NAME_PREFIX = "brand-";

    private BrandTheme() {
    }

    /**
     * 以 base 为底创建品牌主题构建器。
     *
     * @param base 基座主题
     * @return 构建器
     * @throws IllegalArgumentException base 为 null
     */
    public static Builder overlay(Theme base) {
        if (base == null) throw new IllegalArgumentException("base theme must not be null");
        return new Builder(base);
    }

    /** 品牌主题构建器（必填 primary；build 即注册）。 */
    public static final class Builder {
        private final Theme base;
        private Color primary;
        private String name;

        private Builder(Theme base) { this.base = base; }

        /**
         * 品牌主色。
         *
         * @param c 主色
         * @return this
         * @throws IllegalArgumentException c 为 null
         */
        public Builder primary(Color c) {
            if (c == null) throw new IllegalArgumentException("primary must not be null");
            this.primary = c;
            return this;
        }

        /**
         * 注册名（默认 brand-&lt;hex&gt;[-dark|-light]）。
         *
         * @param n 名称
         * @return this
         */
        public Builder name(String n) { this.name = n; return this; }

        /**
         * 构建并注册（ThemeManager 同名 put 覆盖——重品牌即热替换；重切同名不广播，无视觉变化）。
         *
         * @return 品牌主题实例
         * @throws IllegalArgumentException 未设置 primary
         */
        public Theme build() {
            if (primary == null) throw new IllegalArgumentException("primary not set — call primary(Color) first");
            Theme t = base.isDark()
                    ? (Theme) new Dark(primary, resolveName())
                    : (Theme) new Light(primary, resolveName());
            ThemeManager.registerTheme(t);
            return t;
        }

        private String resolveName() {
            if (name != null && !name.trim().isEmpty()) return name;
            return NAME_PREFIX + String.format("%06X", primary.getRGB() & 0xFFFFFF)
                    + (base.isDark() ? "-dark" : "-light");
        }
    }

    /** light 基座品牌主题：覆写主色 + 三个历史字面量派生位改公式（见类注释）。 */
    static final class Light extends ElementLightTheme {
        private final Color primary;
        private final String name;

        Light(Color primary, String name) { this.primary = primary; this.name = name; }

        @Override public Color getPrimary() { return primary; }
        @Override public String getName() { return name; }
        /** α26 主色对 fillBlank 合成（对 #409EFF ≈ 历史 #ECF5FF）。 */
        @Override public Color getPrimaryFillTint() {
            return ElementTheme.composite(new Color(primary.getRed(), primary.getGreen(), primary.getBlue(), 26),
                    getFillBlank());
        }
        /** α76 主色对 fillBlank 合成（对 #409EFF ≈ 历史 #C6E2FF）。 */
        @Override public Color getPrimaryBorderTint() {
            return ElementTheme.composite(new Color(primary.getRed(), primary.getGreen(), primary.getBlue(), 76),
                    getFillBlank());
        }
        /** ensureContrast 派生（AA 由构造保证）。 */
        @Override public Color getPrimaryTextDeep() {
            return ElementTheme.ensureContrast(primary, getFillBlank(), 4.5f);
        }
    }

    /** dark 基座品牌主题：覆写主色 + 三个派生位（基座以 static final 字段覆写短路了接口默认的
     *  虚调用——品牌子类必须显式按公式重算，口径与接口 dark 默认公式一致）。 */
    static final class Dark extends ElementDarkTheme {
        private final Color primary;
        private final String name;

        Dark(Color primary, String name) { this.primary = primary; this.name = name; }

        @Override public Color getPrimary() { return primary; }
        @Override public String getName() { return name; }
        /** α18 主色（接口 dark 默认公式口径）。 */
        @Override public Color getPrimaryFillTint() {
            return new Color(primary.getRed(), primary.getGreen(), primary.getBlue(), 18);
        }
        /** α60 主色对 fillBase 合成不透明（接口 dark 默认公式口径）。 */
        @Override public Color getPrimaryBorderTint() {
            return ElementTheme.composite(
                    new Color(primary.getRed(), primary.getGreen(), primary.getBlue(), 60), getFillBase());
        }
        /** ensureContrast 派生（接口 dark 默认公式口径）。 */
        @Override public Color getPrimaryTextDeep() {
            return ElementTheme.ensureContrast(primary, getFillBlank(), 4.5f);
        }
    }

    /**
     * 导出主题为 properties 文件（theme.base / theme.primary / theme.name）。
     *
     * @param t 主题
     * @param f 目标文件
     * @throws IOException 写失败
     */
    public static void exportTheme(Theme t, File f) throws IOException {
        Properties p = new Properties();
        p.setProperty("theme.base", t.isDark() ? "element-dark" : "element-light");
        p.setProperty("theme.primary", String.format("%06X", t.getPrimary().getRGB() & 0xFFFFFF));
        p.setProperty("theme.name", t.getName());
        OutputStream os = new FileOutputStream(f);
        try { p.store(os, "swing-element-ui brand theme"); } finally { os.close(); }
    }

    /**
     * 从 properties 文件导入品牌主题（导入即构建+注册）。
     *
     * @param f 文件
     * @return 品牌主题
     * @throws IOException 读失败/键缺失
     */
    public static Theme importTheme(File f) throws IOException {
        Properties p = new Properties();
        InputStream is = new FileInputStream(f);
        try { p.load(is); } finally { is.close(); }
        String baseName = p.getProperty("theme.base", "element-light");
        Theme base = "element-dark".equals(baseName) ? (Theme) new ElementDarkTheme() : (Theme) new ElementLightTheme();
        Builder b = overlay(base).primary(new Color(Integer.parseInt(p.getProperty("theme.primary"), 16)));
        String n = p.getProperty("theme.name");
        if (n != null && !n.trim().isEmpty()) b.name(n);
        return b.build();
    }

    /**
     * 自检：IAE 家族 / light 公式派生族（fillTint·borderTint·textDeep AA）/ 虚委托联动
     * （focusRing==textDeep）/ dark 基座零覆写重算（fillTint=α18 主色）/ 注册热替换 /
     * setCurrent 广播 / properties 往返 / 现场恢复。
     */
    public static void selfCheck() {
        boolean threw = false;
        try { BrandTheme.overlay(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "overlay(null) must throw"; threw = false;
        final Builder b0 = BrandTheme.overlay(new ElementLightTheme());
        try { b0.primary(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "primary(null) must throw"; threw = false;
        try { b0.build(); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "未设 primary 的 build 必须 IAE";

        final Color brand = new Color(0x1E, 0x6F, 0xFF);
        // ---- light 基座 ----
        Theme lt = BrandTheme.overlay(new ElementLightTheme()).primary(brand).build();
        assert lt.getPrimary() == brand : "主色覆写";
        assert !lt.isDark();
        ElementTheme.assertContrast(lt.getPrimaryTextDeep(), lt.getFillBlank(), "BrandTheme light textDeep");
        assert lt.getPrimaryTextDeep().getRGB() == ElementTheme.ensureContrast(brand, lt.getFillBlank(), 4.5f).getRGB()
                : "textDeep 应为 ensureContrast 公式派生";
        assert lt.getPrimaryFillTint().getRGB() == ElementTheme.composite(
                new Color(brand.getRed(), brand.getGreen(), brand.getBlue(), 26), lt.getFillBlank()).getRGB()
                : "fillTint 应为 α26 合成公式派生";
        assert lt.getPrimaryBorderTint().getRGB() == ElementTheme.composite(
                new Color(brand.getRed(), brand.getGreen(), brand.getBlue(), 76), lt.getFillBlank()).getRGB()
                : "borderTint 应为 α76 合成公式派生";
        assert lt.getFocusRing().getRGB() == lt.getPrimaryTextDeep().getRGB()
                : "focusRing 虚委托应随 textDeep 联动";
        assert lt.getLink().getRGB() == brand.getRGB() && lt.getLinkHover().getRGB() == lt.getPrimaryTextDeep().getRGB()
                : "link 族虚委托联动";
        assert lt.getName().startsWith(NAME_PREFIX) : "默认名前缀";
        // ---- dark 基座：仅覆写主色，接口默认公式自动重算 ----
        Theme dt = BrandTheme.overlay(new ElementDarkTheme()).primary(brand).build();
        assert dt.isDark();
        Color expectTint = new Color(brand.getRed(), brand.getGreen(), brand.getBlue(), 18);
        assert dt.getPrimaryFillTint().equals(expectTint)
                : "dark fillTint 应=α18 主色（显式公式重算）, got " + dt.getPrimaryFillTint();
        assert dt.getPrimaryTextDeep().getRGB()
                == ElementTheme.ensureContrast(brand, dt.getFillBlank(), 4.5f).getRGB()
                : "dark textDeep 默认公式重算";
        // ---- 注册热替换 + 切换广播 ----
        final int[] fired = {0};
        ThemeManager.ThemeChangeListener probe = new ThemeManager.ThemeChangeListener() {
            /** 计数。 */
            public void onThemeChanged(Theme o, Theme n) { fired[0]++; }
        };
        ThemeManager.addThemeChangeListener(probe);
        // 全新 JVM 首 build 注册的品牌主题会被 registerTheme 设为 current（current==null 时
        // 首个注册者即 current——先归位到基线再测切换广播）
        ThemeManager.ensureDefaultTheme();
        String saved = ThemeManager.getCurrent().getName();
        try {
            ThemeManager.setCurrent("element-light");
            ThemeManager.setCurrent(lt.getName());
            assert ThemeManager.getCurrent() == lt : "注册后可按名切换";
            assert fired[0] >= 1 : "切换应广播监听器";
            Theme rebuild = BrandTheme.overlay(new ElementLightTheme()).primary(brand).name(lt.getName()).build();
            assert rebuild.getName().equals(lt.getName()) : "同名重建热替换（put 覆盖）";
        } finally {
            ThemeManager.removeThemeChangeListener(probe);
            ThemeManager.setCurrent(saved);
        }
        // ---- properties 往返 ----
        try {
            File tmp = File.createTempFile("brand-theme", ".properties");
            tmp.deleteOnExit();
            exportTheme(dt, tmp);
            Theme back = importTheme(tmp);
            assert back.getPrimary().getRGB() == brand.getRGB() : "往返主色一致";
            assert back.isDark() : "往返基座一致（dark）";
            assert back.getName().equals(dt.getName()) : "往返名称一致";
        } catch (IOException e) {
            throw new RuntimeException("export/import roundtrip failed", e);
        }
        assert ThemeManager.getCurrent().getName().equals(saved) : "自检后主题现场恢复";

        System.out.println("BrandTheme self-check OK");
    }

    /**
     * 自检入口。
     */
    public static void main(String[] args) {
        selfCheck();
    }
}
