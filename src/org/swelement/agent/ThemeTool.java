package org.swelement.agent;

import java.awt.Color;
import java.util.LinkedHashMap;
import java.util.Map;

import org.swelement.core.ElementTheme;
import org.swelement.core.theme.ElementDarkTheme;
import org.swelement.core.theme.ElementLightTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeTokenExporter;
import org.swelement.framework.util.MiniJson;

/** ThemeTool——主题 token 导出与 WCAG 对比度预检（R5-3）。
 *  用法：
 *  <pre>java -cp out org.swelement.agent.ThemeTool --tokens light|dark|&lt;主题FQCN&gt;
 *    java -cp out org.swelement.agent.ThemeTool --contrast &lt;#fg&gt; &lt;#bg&gt;
 *    java -cp out org.swelement.agent.ThemeTool --selfcheck</pre>
 *  --tokens 输出 ThemeTokenExporter.toJson（Figma Tokens 格式，顶层键 = 主题名）；
 *  A1 反馈修复：theme 参数除 light|dark 外接受<b>自定义主题 FQCN</b>（公共无参构造、
 *  实现 {@link Theme}，如消费方继承 ElementDarkTheme 覆写 getter 的专属主题类）——
 *  经 {@link #resolveTheme} 反射实例化，自定义主题不再「无法经 MCP/CLI 预览」；
 *  --contrast 输出 {ratio, aa}——ratio 复用 {@link ElementTheme#contrastRatio(Color, Color)}
 *  （库内唯一数学实现，[1,21]），AA 判定 ≥ 4.5（WCAG 2.1 正文级）。 */
public final class ThemeTool {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        if (args.length >= 2 && "--tokens".equals(args[0])) {
            try {
                System.out.println(ThemeTokenExporter.toJson(resolveTheme(args[1])));
            } catch (IllegalArgumentException e) {   // 未知主题名/非法 FQCN：干净退出码而非栈
                System.err.println(e.getMessage());
                System.exit(2);
            }
        } else if (args.length >= 3 && "--contrast".equals(args[0])) {
            System.out.println(MiniJson.write(contrast(args[1], args[2])));
        } else {
            System.err.println("usage: ThemeTool --tokens light|dark|<主题FQCN>"
                    + " | --contrast <#fg> <#bg> | --selfcheck");
            System.exit(2);
        }
    }

    /** A1 反馈修复：主题名解析（ThemeTool --tokens / McpServer theme_tokens /
     *  UiRenderTool --theme 三处单份实现）——light|dark → 内置实例；其余按 FQCN
     *  反射实例化（公共无参构造、实现 {@link Theme}），自定义主题类由此可预览。
     *
     *  @param name light / dark / 自定义主题 FQCN
     *  @return 主题实例
     *  @throws IllegalArgumentException 名为空 / 类不存在 / 未实现 Theme / 无公共无参构造 / 实例化失败
     */
    public static Theme resolveTheme(String name) {
        if (name == null || name.trim().isEmpty())
            throw new IllegalArgumentException("theme 名不可为空（light | dark | 自定义主题 FQCN）");
        if ("light".equals(name)) return new ElementLightTheme();
        if ("dark".equals(name)) return new ElementDarkTheme();
        Class<?> k;
        try {
            k = Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalArgumentException(
                    "theme 仅支持 light | dark | 自定义主题 FQCN，未知: " + name);
        }
        if (!Theme.class.isAssignableFrom(k))
            throw new IllegalArgumentException(name + " 未实现 org.swelement.core.theme.Theme");
        try {
            return (Theme) k.getConstructor().newInstance();
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException(name + " 缺公共无参构造（自定义主题须可反射实例化）");
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new IllegalArgumentException(name + " 实例化失败: " + cause);
        }
    }

    /** 对比度预检：{ratio(保留两位), aa(≥4.5)}；非法色值抛 IllegalArgumentException。 */
    public static Map<String, Object> contrast(String fgHex, String bgHex) {
        float ratio = ElementTheme.contrastRatio(decode(fgHex), decode(bgHex));
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("ratio", Double.valueOf(Math.round(ratio * 100.0) / 100.0));
        r.put("aa", Boolean.valueOf(ratio >= 4.5f));
        return r;
    }

    /** 解析 #RRGGBB（# 可省略）；长度/字符非法抛 IllegalArgumentException。 */
    static Color decode(String hex) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        if (h.length() != 6 || !h.matches("[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("颜色须为 #RRGGBB: " + hex);
        }
        return new Color(Integer.parseInt(h, 16));
    }

    static void selfCheck() {
        Map<String, Object> bw = contrast("#000000", "#ffffff");
        double ratio = ((Number) bw.get("ratio")).doubleValue();
        assert ratio >= 20 && ratio <= 22 : "黑白对比度应≈21，实际 " + ratio;
        assert Boolean.TRUE.equals(bw.get("aa")) : "黑白应判 AA";
        Map<String, Object> gray = contrast("#777777", "#ffffff");
        assert Boolean.FALSE.equals(gray.get("aa"))
                : "#777777 on #ffffff 应不达 AA（≈4.48）: " + gray;
        Map<String, Object> theme = contrast("#ffffff", "#000000");
        assert ((Number) theme.get("ratio")).doubleValue() == ratio : "对比度应对称";
        boolean threw = false;
        try { decode("#12345"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非法色值应拒绝";
        String light = ThemeTokenExporter.toJson(new ElementLightTheme());
        String dark = ThemeTokenExporter.toJson(new ElementDarkTheme());
        assert light != null && light.length() > 100 && dark.length() > 100 : "tokens JSON 应非平凡";
        assert !light.equals(dark) : "明暗主题 tokens 应不同";
        // A1 反馈修复：自定义主题 FQCN 解析——覆写 getter 的子类导出的是覆写值，
        // 而非基类静态常量（B2 同根问题的 CLI 侧验证）
        assert resolveTheme("light") instanceof ElementLightTheme : "light 别名";
        assert resolveTheme("dark") instanceof ElementDarkTheme : "dark 别名";
        assert resolveTheme("org.swelement.core.theme.ElementDarkTheme").getName()
                .equals(new ElementDarkTheme().getName()) : "库内 FQCN 直达";
        ProbeCustomTheme probe = (ProbeCustomTheme) resolveTheme(ProbeCustomTheme.class.getName());
        assert probe.getPrimary().equals(ProbeCustomTheme.PRIMARY_OVERRIDE) : "覆写 getter 生效";
        String probeJson = ThemeTokenExporter.toJson(resolveTheme(ProbeCustomTheme.class.getName()));
        assert probeJson.contains(ProbeCustomTheme.PRIMARY_OVERRIDE_HEX) : "tokens 应含覆写主色";
        boolean themeThrew = false;
        try { resolveTheme("no.such.ThemeClass"); } catch (IllegalArgumentException e) { themeThrew = true; }
        assert themeThrew : "未知 FQCN 应 IAE"; themeThrew = false;
        try { resolveTheme("java.lang.String"); } catch (IllegalArgumentException e) { themeThrew = true; }
        assert themeThrew : "非 Theme 类应 IAE"; themeThrew = false;
        try { resolveTheme(""); } catch (IllegalArgumentException e) { themeThrew = true; }
        assert themeThrew : "空名应 IAE";
        System.out.println("ThemeTool selfCheck OK");
    }

    /** A1 自检探针：模拟消费方自定义主题（继承 ElementDarkTheme 覆写 getter）——
     *  无公共无参构造问题（隐式 public 无参），覆写主色可被反射路径读出。 */
    public static final class ProbeCustomTheme extends ElementDarkTheme {
        /** 覆写主色（深青，对深底对比度达标——色值本身不在本探针断言范围）。 */
        public static final java.awt.Color PRIMARY_OVERRIDE = new java.awt.Color(0x0B, 0x7A, 0x8A);
        /** {@link #PRIMARY_OVERRIDE} 的 #RRGGBB 形态（JSON 包含性断言用；导出器用大写 %02X）。 */
        public static final String PRIMARY_OVERRIDE_HEX = "#0B7A8A";
        @Override public java.awt.Color getPrimary() { return PRIMARY_OVERRIDE; }
    }
}
