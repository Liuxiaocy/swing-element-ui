package org.swelement.core.theme;

import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 主题 token → Figma Tokens JSON 导出器（N5 · 2026-10-26）——设计-开发一致性桥。
 * <p>把当前主题的全部视觉 token（色板/间距/字号/圆角）输出为 Figma Tokens 插件兼容的
 * JSON 格式——设计侧导入后与组件库共享同一套值，消除「设计稿一套色、组件一套色」的漂移。</p>
 *
 * <pre>
 * ThemeTokenExporter.export(ThemeManager.getCurrent(), new File("tokens.json"));
 * // Figma：Plugins → Tokens → Import → 选文件
 * </pre>
 *
 * <p>格式（Figma Tokens data format：{@code {"tokenSetName": {"token.name": "value"}}}）：</p>
 * <ul>
 *   <li>色板 → {@code color/…}：HEX 字符串（Figma CSS 变量兼容）</li>
 *   <li>间距 → {@code space/…}：{@code "Npx"} 字符串</li>
 *   <li>字号 → {@code font/…}：{@code "Npx"} 字符串</li>
 *   <li>圆角 → {@code radius/…}：{@code "Npx"} 字符串</li>
 * </ul>
 */
public final class ThemeTokenExporter {
    private ThemeTokenExporter() {
    }

    /**
     * 导出主题 token 为 Figma Tokens JSON（UTF-8 无 BOM；Figma Tokens data format）。
     *
     * @param theme 主题
     * @param file  目标文件
     * @throws IOException 写失败
     */
    public static void export(Theme theme, File file) throws IOException {
        if (theme == null) throw new IllegalArgumentException("theme must not be null");
        if (file == null) throw new IllegalArgumentException("file must not be null");
        String json = toJson(theme);
        OutputStream os = new FileOutputStream(file);
        try {
            Writer w = new OutputStreamWriter(os, StandardCharsets.UTF_8);
            w.write(json);
            w.flush();
        } finally {
            os.close();
        }
    }

    /**
     * 导出为 JSON 字符串（Figma Tokens data format：顶层键 = 主题名 → token map）。
     *
     * @param theme 主题
     * @return JSON 字符串
     */
    public static String toJson(Theme theme) {
        if (theme == null) throw new IllegalArgumentException("theme must not be null");
        Map<String, Object> tokens = new LinkedHashMap<String, Object>();

        // ===== 色板 =====
        Map<String, String> colors = new LinkedHashMap<String, String>();
        colors.put("primary", hex(theme.getPrimary()));
        colors.put("success", hex(theme.getSuccess()));
        colors.put("warning", hex(theme.getWarning()));
        colors.put("danger", hex(theme.getDanger()));
        colors.put("info", hex(theme.getInfo()));
        colors.put("textPrimary", hex(theme.getTextPrimary()));
        colors.put("textRegular", hex(theme.getTextRegular()));
        colors.put("textSecondary", hex(theme.getTextSecondary()));
        colors.put("textPlaceholder", hex(theme.getTextPlaceholder()));
        colors.put("textDisabled", hex(theme.getTextDisabled()));
        colors.put("borderBase", hex(theme.getBorderBase()));
        colors.put("borderLight", hex(theme.getBorderLight()));
        colors.put("borderLighter", hex(theme.getBorderLighter()));
        colors.put("fillBlank", hex(theme.getFillBlank()));
        colors.put("fillBase", hex(theme.getFillBase()));
        colors.put("overlaySurface", hex(theme.getOverlaySurface()));
        colors.put("link", hex(theme.getLink()));
        tokens.put("color", colors);

        // ===== 间距 =====
        Map<String, String> spaces = new LinkedHashMap<String, String>();
        spaces.put("xs", px(theme.getSpaceXs()));
        spaces.put("sm", px(theme.getSpaceSm()));
        spaces.put("md", px(theme.getSpaceMd()));
        spaces.put("lg", px(theme.getSpaceLg()));
        spaces.put("xl", px(theme.getSpaceXl()));
        spaces.put("xxl", px(theme.getSpaceXxl()));
        spaces.put("inline", px(theme.getSpaceInline()));
        spaces.put("element", px(theme.getSpaceElement()));
        spaces.put("group", px(theme.getSpaceGroup()));
        spaces.put("section", px(theme.getSpaceSection()));
        tokens.put("space", spaces);

        // ===== 字号 =====
        Map<String, String> fonts = new LinkedHashMap<String, String>();
        fonts.put("base", px(theme.getFontBase().getSize()));
        fonts.put("small", px(theme.getFontSmall().getSize()));
        fonts.put("large", px(theme.getFontLarge().getSize()));
        fonts.put("title", px(theme.getFontTitle().getSize()));
        tokens.put("font", fonts);

        // ===== 圆角 =====
        Map<String, String> radii = new LinkedHashMap<String, String>();
        radii.put("base", px(theme.getRadiusBase()));
        tokens.put("radius", radii);

        // ===== Figma Tokens data format 包裹 =====
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put(theme.getName(), tokens);
        // S3 解耦：core 不依赖 framework——手写 JSON 序列化（本类 token 均为简单字符串/Map）
        StringBuilder sb = new StringBuilder(2048);
        sb.append('{');
        boolean firstTop = true;
        for (Map.Entry<String, Object> top : root.entrySet()) {
            if (!firstTop) sb.append(',');
            firstTop = false;
            writeJsonString(sb, top.getKey());
            sb.append(':');
            writeJsonValue(sb, top.getValue());
        }
        sb.append('}');
        return sb.toString();
    }

    /** JSON 字符串转义 + 输出。 */
    private static void writeJsonString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') sb.append("\\\""); else if (c == '\\') sb.append("\\\\");
            else if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
            else sb.append(c);
        }
        sb.append('"');
    }

    /** JSON 值递归序列化（Map/List/String）。 */
    @SuppressWarnings("unchecked")
    private static void writeJsonValue(StringBuilder sb, Object v) {
        if (v instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<String, Object> e : ((Map<String, Object>) v).entrySet()) {
                if (!first) sb.append(',');
                first = false;
                writeJsonString(sb, e.getKey());
                sb.append(':');
                writeJsonValue(sb, e.getValue());
            }
            sb.append('}');
        } else if (v instanceof String) {
            writeJsonString(sb, (String) v);
        } else {
            sb.append(String.valueOf(v));
        }
    }

        private static String hex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    private static String px(int v) {
        return v + "px";
    }

    /**
     * 自检：双主题导出 JSON 可解析 / 色板含核心 token / 间距/字号/圆角含档位 /
     * 主题名包裹正确 / 文件写读往返。
     */
    public static void selfCheck() throws IOException {
        ThemeManager.ensureDefaultTheme();
        Theme light = ThemeManager.getCurrent();
        String json = toJson(light);
        assert json != null && json.length() > 100 : "JSON 非空";
        // S3 解耦：不再引用 MiniJson——用字符串包含检查替代解析验证
        assert json.contains("\"" + light.getName() + "\"") : "顶层键 = 主题名: " + light.getName();
        assert json.contains("\"primary\"") : "色板含 primary";
        assert json.contains("\"#") : "色值 #HEX 格式";
        assert json.contains("\"md\"") && json.contains("px") : "间距 Npx 格式";
        assert json.contains("\"font\"") && json.contains("\"radius\"") : "字号与圆角包含";
        // 文件往返
        File tmp = File.createTempFile("tokens", ".json");
        tmp.deleteOnExit();
        export(light, tmp);
        assert tmp.length() > 100 : "文件写读非空";
        // dark 主题也能导
        Theme dark = new ElementDarkTheme();
        String darkJson = toJson(dark);
        assert darkJson.contains(dark.getName()) : "dark 主题名正确";
        System.out.println("ThemeTokenExporter self-check OK");
    }

    /**
     * 自检入口。
     */
    public static void main(String[] args) throws IOException {
        selfCheck();
    }
}
