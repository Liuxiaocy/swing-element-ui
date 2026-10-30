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
 *  <pre>java -cp out org.swelement.agent.ThemeTool --tokens light|dark
 *    java -cp out org.swelement.agent.ThemeTool --contrast &lt;#fg&gt; &lt;#bg&gt;
 *    java -cp out org.swelement.agent.ThemeTool --selfcheck</pre>
 *  --tokens 输出 ThemeTokenExporter.toJson（Figma Tokens 格式，顶层键 = 主题名）；
 *  --contrast 输出 {ratio, aa}——ratio 复用 {@link ElementTheme#contrastRatio(Color, Color)}
 *  （库内唯一数学实现，[1,21]），AA 判定 ≥ 4.5（WCAG 2.1 正文级）。 */
public final class ThemeTool {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        if (args.length >= 2 && "--tokens".equals(args[0])) {
            if (!"light".equals(args[1]) && !"dark".equals(args[1])) {
                System.err.println("--tokens 仅支持 light|dark: " + args[1]);
                System.exit(2);
            }
            Theme t = "dark".equals(args[1]) ? (Theme) new ElementDarkTheme() : (Theme) new ElementLightTheme();
            System.out.println(ThemeTokenExporter.toJson(t));
        } else if (args.length >= 3 && "--contrast".equals(args[0])) {
            System.out.println(MiniJson.write(contrast(args[1], args[2])));
        } else {
            System.err.println("usage: ThemeTool --tokens light|dark | --contrast <#fg> <#bg> | --selfcheck");
            System.exit(2);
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
        System.out.println("ThemeTool selfCheck OK");
    }
}
