package org.swelement.ui;

import org.swelement.core.ElementTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Markdown 富文本渲染器（AI 组件族 2/4）——LLM 回复的零依赖 markdown 展示组件。
 *
 * <p>用法：
 * <pre>{@code
 *   AstMarkdown md = new AstMarkdown();
 *   panel.add(md);
 *   md.setMarkdown("# 标题\n\n段落 **粗体** *斜体* `行内码` [链接](https://example.com)\n\n"
 *           + "```java\nSystem.out.println(\"代码块\");\n```\n\n- 列表项\n\n> 引用\n\n---");
 * }</pre></p>
 *
 * <p>设计：
 * <ul>
 *   <li>组合原生 {@link JTextPane} + {@link DefaultStyledDocument}（同 {@link AstInput}
 *       组合 JTextField 的先例）：JTextPane 默认 StyledEditorKit 自动换行，不引入
 *       自定义 EditorKit；{@code setEditable(false)} 只读可选中文本。</li>
 *   <li>解析分两级：<b>块级</b>逐行状态机（围栏 {@code ```} / 标题 {@code #} / 列表
 *       {@code -} {@code *} {@code 1.} / 引用 {@code &gt;} / 分隔线 {@code ---} / 空行分组），
 *       产物 {@link MarkdownDoc}（包内可见，{@link #parse} 静态直取）；
 *       <b>内联</b>单遍扫描 {@code **} {@code *} {@code `} {@code [} 四 token，
 *       产物为 (text,attr) 段序列 {@link Inline}。</li>
 *   <li>主题映射全走 token：正文 textRegular、标题 textPrimary（字号 = 基础字号 +
 *       {@link #headingStep} 档，h1=+2 / h2=+1 / h3..h6=+0，粗体，family/size 派生自
 *       {@code theme().getFontBase()}）、行内码 primary 底 fillLight、代码块底 fillLight +
 *       等宽字体（{@link Font#MONOSPACED} 常量族——主题暂无 mono token，字号取
 *       fontBase 档，非硬编码 family 名）、链接 primary + 下划线、引用左条 borderBase +
 *       左缩进 spaceMd + 文字 textRegular、HR borderBase、段距 spaceSm。</li>
 *   <li>primary 作前景时经 {@code ensureContrastMemo} 对所在底派生到 WCAG AA
 *       （light 原生 primary 对白仅 2.78:1；dark 本达标原样返回——零损耗）。</li>
 *   <li>主题热切：ThemeChangeListener → 原文重放全量重渲；removeNotify 移除监听
 *       （{@link #themeListenerCount()} 包内计数钩子），dispose 终态后重挂不复活。</li>
 *   <li>线程模型：setMarkdown 任意线程可调（内部 invokeLater 落 EDT，EDT 直行）。</li>
 * </ul></p>
 */
public class AstMarkdown extends AstDisplayComponent {

    /** 首选宽度上限（px，无容器约束时的量尺宽上限，同 AstTypewriter PREF_W 惯例）。 */
    private static final int PREF_MAX_W = 560;

    /** 原始 markdown 文本（null 归一为空串；EDT 写 / volatile 供跨线程 getMarkdown 读）。 */
    private volatile String markdown = "";
    /** 最近一次解析结果（EDT 写；volatile 供 getBlockCount 跨线程读）。 */
    private volatile MarkdownDoc parsed = new MarkdownDoc(new ArrayList<Block>());
    /** 引用块的文档偏移区间 [start,end)（左条绘制用；重渲时重建）。 */
    private final List<int[]> quoteRanges = new ArrayList<int[]>();
    /** 分隔线段落的文档偏移区间 [start,end)（水平线绘制用；重渲时重建）。 */
    private final List<int[]> hrRanges = new ArrayList<int[]>();

    /** 内嵌只读文本面板（组合原生件，AstInput 同构先例）。 */
    private final JTextPane pane;

    /** 当前实例的主题广播是否挂载（镜像基类注册状态：构造期注册→出层摘除→重挂恢复→dispose 终态）。 */
    private boolean themeBroadcastActive = true;
    /** 挂载主题广播的实例计数（selfCheck ⑦ 的包内监听计数钩子）。 */
    private static final AtomicInteger LIVE_THEME_LISTENERS = new AtomicInteger();

    /**
     * 构造空 markdown 的渲染器（内嵌 JTextPane 只读、透明底、spaceSm 内边距）。
     */
    public AstMarkdown() {
        setLayout(new BorderLayout());
        pane = new JTextPane();
        pane.setEditable(false);
        pane.setOpaque(false);
        pane.setMargin(new Insets(0, 0, 0, 0));
        applyTextBasics();
        add(pane, BorderLayout.CENTER);
        LIVE_THEME_LISTENERS.incrementAndGet();
        rerender();
    }

    // ==================== 数据模型（包内解析模型，selfCheck 直测面） ====================

    /** 块种类（v1 语法子集：无表格/图片/嵌套列表/HTML）。 */
    enum BlockKind { HEADING, PARAGRAPH, CODE, LIST, QUOTE, HR }

    /**
     * 内联段：文本 + 标记位（粗/斜/行内码/链接）。链接 URL 不渲染（v1 仅样式，
     * 无点击回调），故只携带 link 标记。
     */
    static final class Inline {
        /** 段文本。 */
        final String text;
        /** 粗体标记。 */
        final boolean bold;
        /** 斜体标记。 */
        final boolean italic;
        /** 行内码标记（内容字面量，不再嵌套解析）。 */
        final boolean code;
        /** 链接标记（primary + 下划线）。 */
        final boolean link;

        Inline(String text, boolean bold, boolean italic, boolean code, boolean link) {
            this.text = text;
            this.bold = bold;
            this.italic = italic;
            this.code = code;
            this.link = link;
        }
    }

    /**
     * 块：类型 + 元数据 + 行数据。
     * <ul>
     *   <li>HEADING：level 1-6，rows 单行；</li>
     *   <li>PARAGRAPH：连续普通行以空格连接为单行（软换行合并，v1 口径）；</li>
     *   <li>CODE：codeLines 为围栏内原始行（围栏行已剥，缩进保留）；</li>
     *   <li>LIST：rows 每项一行，行首段为标记（"• " / "3. "）+ 内容段；</li>
     *   <li>QUOTE：rows 每源行一行；</li>
     *   <li>HR：无行数据。</li>
     * </ul>
     */
    static final class Block {
        /** 块类型。 */
        final BlockKind kind;
        /** HEADING 级别（1-6）；其余 0。 */
        final int level;
        /** LIST 是否有序；其余 false。 */
        final boolean ordered;
        /** 行数据（HEADING/PARAGRAPH/QUOTE/LIST；CODE/HR 为空表）。 */
        final List<List<Inline>> rows;
        /** CODE 原始行；其余空表。 */
        final List<String> codeLines;

        Block(BlockKind kind, int level, boolean ordered, List<List<Inline>> rows, List<String> codeLines) {
            this.kind = kind;
            this.level = level;
            this.ordered = ordered;
            this.rows = rows;
            this.codeLines = codeLines;
        }
    }

    /** 解析产物：顶层块序列（连续列表项合并为一个组块）。 */
    static final class MarkdownDoc {
        private final List<Block> blocks;

        MarkdownDoc(List<Block> blocks) {
            this.blocks = blocks;
        }

        /** 顶层块列表（保序）。 */
        List<Block> blocks() {
            return blocks;
        }

        /** 顶层块数（getBlockCount 的模型源）。 */
        int size() {
            return blocks.size();
        }
    }

    // ==================== 解析（块级状态机 + 内联单遍扫描） ====================

    /**
     * 解析 markdown 文本为块序列（静态、包内，selfCheck 直测面——无外部消费者）。null 视为空串；
     * 未闭合围栏容忍（累积行为一个 CODE 块）；CRLF 行尾兼容。
     *
     * @param src markdown 原文
     * @return 块序列文档（永不为 null）
     */
    static MarkdownDoc parse(String src) {
        return new BlockParser().parse(src);
    }

    /**
     * 块级解析器：逐行状态机（MiniJson 同款「游标类 + 状态字段」结构）。
     * <p>每行按 围栏→空行→标题→围栏开→HR→引用→无序→有序→普通段 的优先级分类；
     * 空行冲刷全部开放组（段落/引用/列表）；列表组内有序/无序交替时先闭合旧组。</p>
     */
    private static final class BlockParser {
        /** 顶层块累积。 */
        final List<Block> blocks = new ArrayList<Block>();
        /** 当前段落累积行（连续普通行，闭合时以空格连接为单行——软换行合并，v1 口径）。 */
        final List<String> para = new ArrayList<String>();
        /** 当前引用累积行（null = 未开）。 */
        List<String> quote;
        /** 当前列表组累积行（null = 未开）。 */
        List<List<Inline>> list;
        /** 当前列表组是否有序。 */
        boolean listOrdered;
        /** 当前围栏代码累积行（null = 未在围栏内）。 */
        List<String> code;

        /**
         * 解析主循环。
         *
         * @param src 原文（null 视为空串）
         * @return 块序列文档
         */
        MarkdownDoc parse(String src) {
            String s = src == null ? "" : src;
            String[] rawLines = s.split("\n", -1);
            for (String raw : rawLines) {
                String line = raw.endsWith("\r") ? raw.substring(0, raw.length() - 1) : raw;
                String t = line.trim();
                if (code != null) {   // 围栏内：唯一出口是尾围栏行，其余原样入代码块
                    if (t.startsWith("```")) {
                        blocks.add(new Block(BlockKind.CODE, 0, false,
                                Collections.<List<Inline>>emptyList(), code));
                        code = null;
                    } else {
                        code.add(line);
                    }
                    continue;
                }
                if (t.isEmpty()) {
                    closeAll();
                    continue;
                }
                int level = headingLevel(t);
                if (level > 0) {
                    closeAll();
                    List<List<Inline>> rows = new ArrayList<List<Inline>>();
                    rows.add(parseInline(t.substring(level).trim()));
                    blocks.add(new Block(BlockKind.HEADING, level, false, rows,
                            Collections.<String>emptyList()));
                    continue;
                }
                if (t.startsWith("```")) {
                    closeAll();
                    code = new ArrayList<String>();
                    continue;
                }
                if (isHr(t)) {
                    closeAll();
                    blocks.add(new Block(BlockKind.HR, 0, false,
                            Collections.<List<Inline>>emptyList(), Collections.<String>emptyList()));
                    continue;
                }
                if (t.startsWith(">")) {
                    closePara();
                    closeList();
                    if (quote == null) quote = new ArrayList<String>();
                    String body = t.substring(1);
                    quote.add(body.startsWith(" ") ? body.substring(1) : body);
                    continue;
                }
                String ul = listItem(t, false);
                if (ul != null) {
                    closePara();
                    closeQuote();
                    openList(false);
                    addListItem("• ", ul);
                    continue;
                }
                String ol = listItem(t, true);
                if (ol != null) {
                    closePara();
                    closeQuote();
                    openList(true);
                    addListItem(t.substring(0, t.indexOf('.') + 1) + " ", ol);
                    continue;
                }
                closeQuote();
                closeList();
                para.add(t);
            }
            closeAll();
            if (code != null) {   // 未闭合围栏：容忍（累积行作为一个 CODE 块）
                blocks.add(new Block(BlockKind.CODE, 0, false,
                        Collections.<List<Inline>>emptyList(), code));
            }
            return new MarkdownDoc(blocks);
        }

        /** 冲刷全部开放组（空行/块级边界行调用）。 */
        void closeAll() {
            closePara();
            closeQuote();
            closeList();
        }

        /** 段落组闭合：累积行空格连接为单行入块。 */
        void closePara() {
            if (para.isEmpty()) return;
            List<List<Inline>> rows = new ArrayList<List<Inline>>();
            rows.add(parseInline(join(para)));
            blocks.add(new Block(BlockKind.PARAGRAPH, 0, false, rows, Collections.<String>emptyList()));
            para.clear();
        }

        /** 引用组闭合：每源行一行入块。 */
        void closeQuote() {
            if (quote == null) return;
            List<List<Inline>> rows = new ArrayList<List<Inline>>();
            for (String q : quote) rows.add(parseInline(q));
            blocks.add(new Block(BlockKind.QUOTE, 0, false, rows, Collections.<String>emptyList()));
            quote = null;
        }

        /** 列表组闭合。 */
        void closeList() {
            if (list == null) return;
            blocks.add(new Block(BlockKind.LIST, 0, listOrdered, list, Collections.<String>emptyList()));
            list = null;
        }

        /** 开列表组（有序性切换时先闭合旧组——两类列表不合并）。 */
        void openList(boolean ordered) {
            if (list != null && listOrdered != ordered) closeList();
            if (list == null) {
                list = new ArrayList<List<Inline>>();
                listOrdered = ordered;
            }
        }

        /** 列表项入组：行首标记段（"• " / "3. "）+ 内容段。 */
        void addListItem(String marker, String content) {
            List<Inline> row = new ArrayList<Inline>();
            row.add(new Inline(marker, false, false, false, false));
            row.addAll(parseInline(content));
            list.add(row);
        }

        /** 行列表以单空格连接（软换行合并）。 */
        private static String join(List<String> lines) {
            StringBuilder sb = new StringBuilder();
            for (String l : lines) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(l);
            }
            return sb.toString();
        }
    }

    /**
     * 标题级别：1-6 个 {@code #} 后随空白或行尾 → 级别；否则 0（非标题行）。
     *
     * @param t 去空白后的行
     * @return 标题级别（1-6），非标题返回 0
     */
    private static int headingLevel(String t) {
        int n = 0;
        while (n < t.length() && t.charAt(n) == '#') n++;
        if (n >= 1 && n <= 6 && (n == t.length() || t.charAt(n) == ' ' || t.charAt(n) == '\t')) return n;
        return 0;
    }

    /**
     * 分隔线判定：整行 ≥3 个连字符（v1 语法子集仅认 {@code ---}）。
     *
     * @param t 去空白后的行
     * @return true 为分隔线
     */
    private static boolean isHr(String t) {
        if (t.length() < 3) return false;
        for (int i = 0; i < t.length(); i++) if (t.charAt(i) != '-') return false;
        return true;
    }

    /**
     * 列表项内容提取。无序认 {@code -} / {@code *} 后随空白（或整行仅标记）；
     * 有序认 1-9 位数字 + {@code .} + 空白/行尾（标记原文由调用方另行保留）。
     *
     * @param t       去空白后的行
     * @param ordered true 提取有序项，false 提取无序项
     * @return 项内容；非该类列表行返回 null
     */
    private static String listItem(String t, boolean ordered) {
        if (!ordered) {
            if (t.equals("-") || t.equals("*")) return "";
            if (t.startsWith("- ") || t.startsWith("* ")) return t.substring(2).trim();
            return null;
        }
        int n = 0;
        while (n < t.length() && Character.isDigit(t.charAt(n))) n++;
        if (n < 1 || n > 9) return null;
        if (n >= t.length() || t.charAt(n) != '.') return null;
        if (n + 1 < t.length() && t.charAt(n + 1) != ' ' && t.charAt(n + 1) != '\t') return null;
        return t.substring(n + 1).trim();
    }

    // ==================== 内联解析（单遍扫描） ====================

    /**
     * 内联解析入口：单行文本 → (text,attr) 段序列。
     *
     * @param s 单行文本
     * @return 内联段列表（空行返回空表）
     */
    private static List<Inline> parseInline(String s) {
        List<Inline> out = new ArrayList<Inline>();
        scan(s == null ? "" : s, false, false, out);
        return out;
    }

    /**
     * 内联单遍扫描：{@code **}(粗) / {@code *}(斜) / {@code `}(行内码) / {@code [..](..)}(链接)
     * 四 token。配对成功则递归解析内侧（粗/斜内可嵌行内码/链接）；未配对标记按字面量
     * 原样保留；行内码内容为字面量（不再嵌套解析）；链接 URL 不入模型（v1 仅样式）。
     *
     * @param s      待扫描文本
     * @param bold   外层粗体态
     * @param italic 外层斜体态
     * @param out    段序列输出
     */
    private static void scan(String s, boolean bold, boolean italic, List<Inline> out) {
        int n = s.length(), i = 0, seg = 0;
        while (i < n) {
            char c = s.charAt(i);
            if (c == '*' && i + 1 < n && s.charAt(i + 1) == '*') {
                int close = s.indexOf("**", i + 2);
                if (close >= 0) {
                    if (i > seg) out.add(new Inline(s.substring(seg, i), bold, italic, false, false));
                    scan(s.substring(i + 2, close), true, italic, out);
                    i = close + 2;
                    seg = i;
                    continue;
                }
                i += 2;   // 未闭合 **：字面量保留
                continue;
            }
            if (c == '*') {
                int close = findStarClose(s, i + 1);
                if (close >= 0) {
                    if (i > seg) out.add(new Inline(s.substring(seg, i), bold, italic, false, false));
                    scan(s.substring(i + 1, close), bold, true, out);
                    i = close + 1;
                    seg = i;
                    continue;
                }
                i++;
                continue;
            }
            if (c == '`') {
                int close = s.indexOf('`', i + 1);
                if (close >= 0) {
                    if (i > seg) out.add(new Inline(s.substring(seg, i), bold, italic, false, false));
                    out.add(new Inline(s.substring(i + 1, close), bold, italic, true, false));
                    i = close + 1;
                    seg = i;
                    continue;
                }
                i++;
                continue;
            }
            if (c == '[') {
                int rb = s.indexOf(']', i + 1);
                if (rb > i && rb + 1 < n && s.charAt(rb + 1) == '(') {
                    int rp = s.indexOf(')', rb + 2);
                    if (rp > rb + 1) {
                        if (i > seg) out.add(new Inline(s.substring(seg, i), bold, italic, false, false));
                        out.add(new Inline(s.substring(i + 1, rb), bold, italic, false, true));
                        i = rp + 1;
                        seg = i;
                        continue;
                    }
                }
                i++;
                continue;
            }
            i++;
        }
        if (n > seg) out.add(new Inline(s.substring(seg), bold, italic, false, false));
    }

    /**
     * 单星闭合位查找：跳过 {@code **}（属粗体标记的星对），返回孤立 {@code *} 位置。
     *
     * @param s    文本
     * @param from 起始位
     * @return 孤立星位置；无则 -1
     */
    private static int findStarClose(String s, int from) {
        int j = from;
        while (j < s.length()) {
            if (s.charAt(j) == '*') {
                if (j + 1 < s.length() && s.charAt(j + 1) == '*') {
                    j += 2;
                    continue;
                }
                return j;
            }
            j++;
        }
        return -1;
    }

    // ==================== 渲染（StyledDocument 组装） ====================

    /**
     * 标题字号档：h1=+2 / h2=+1 / h3..h6=+0（基础字号派生档位，全部粗体区分层级）。
     *
     * @param level 标题级别 1-6
     * @return 相对基础字号的加档
     */
    static int headingStep(int level) {
        return Math.max(0, 3 - Math.max(1, Math.min(6, level)));
    }

    /** 等宽字体族（JDK 常量，非硬编码 family 名；主题暂无 mono token，javadoc 口径见类注释）。 */
    private static String monoFamily() {
        return Font.MONOSPACED;
    }

    /** 链接墨：primary 对正文底（fillBlank）派生到 AA（dark 本达标原样返回）。 */
    private Color linkInk() {
        return ElementTheme.ensureContrastMemo(theme().getPrimary(), theme().getFillBlank(), 4.5f);
    }

    /** 行内码墨：primary 对 fillLight 派生到 AA（dark 本达标原样返回）。 */
    private Color codeInk() {
        return ElementTheme.ensureContrastMemo(theme().getPrimary(), theme().getFillLight(), 4.5f);
    }

    /** 文本面板内边距（spaceSm，组内语义）。 */
    private int pad() {
        return theme().getSpaceSm();
    }

    /** 引用块左缩进（spaceMd）。 */
    private int quoteIndent() {
        return theme().getSpaceMd();
    }

    /** 引用左条宽（spaceXs）。 */
    private int quoteBarW() {
        return theme().getSpaceXs();
    }

    /**
     * 应用主题相关的基础外观（面板底/前景/字体/内边距——主题热切后随重渲刷新）。
     */
    private void applyTextBasics() {
        pane.setBackground(theme().getFillBlank());
        pane.setForeground(theme().getTextRegular());
        pane.setFont(theme().getFontBase());
        pane.setBorder(BorderFactory.createEmptyBorder(pad(), pad(), pad(), pad()));
    }

    /**
     * 全量重渲：以最近一次解析结果离屏组装全新 {@link DefaultStyledDocument} 后整体换装
     * （原文重放——主题热切路径同源），并重建引用/分隔线绘制区间。仅在 EDT 调用。
     */
    private void rerender() {
        quoteRanges.clear();
        hrRanges.clear();
        applyTextBasics();
        DefaultStyledDocument d = new DefaultStyledDocument();
        try {
            boolean first = true;
            for (Block b : parsed.blocks()) {
                if (!first) d.insertString(d.getLength(), "\n", null);
                first = false;
                appendBlock(d, b);
            }
        } catch (BadLocationException e) {
            throw new IllegalStateException("markdown render failed", e);
        }
        pane.setStyledDocument(d);
        revalidate();
        repaint();
    }

    /**
     * 单块装配：按块类型插入运行文本并落段属性（replace=true——段落分裂继承的旧键
     * 全量覆盖，防前块 LeftIndent 等键泄漏到后块）。多行块（代码/列表/引用）逐行
     * 落段属性：首行 SpaceAbove / 末行 SpaceBelow，行间零段距。
     *
     * @param d 目标文档
     * @param b 待装配块
     * @throws BadLocationException 插入越界（内部不变量破坏时）
     */
    private void appendBlock(DefaultStyledDocument d, Block b) throws BadLocationException {
        switch (b.kind) {
            case HEADING: {
                int start = d.getLength();
                insertRuns(d, b.rows.get(0), headingRun(b.level));
                if (d.getLength() == start) d.insertString(start, " ", headingRun(b.level));
                setPara(d, start, paraAttrs(true, true, 0, null, null));
                break;
            }
            case PARAGRAPH: {
                int start = d.getLength();
                insertRuns(d, b.rows.get(0), bodyRun());
                if (d.getLength() == start) d.insertString(start, " ", bodyRun());
                setPara(d, start, paraAttrs(true, true, 0, null, null));
                break;
            }
            case CODE: {
                int lines = b.codeLines.size();
                if (lines == 0) {   // 空代码块（仅围栏）：占位空段保底块高
                    int start = d.getLength();
                    d.insertString(start, " ", codeRun());
                    setPara(d, start, paraAttrs(true, true, 0, theme().getFillLight(), monoFamily()));
                    break;
                }
                for (int i = 0; i < lines; i++) {
                    if (i > 0) d.insertString(d.getLength(), "\n", null);
                    int start = d.getLength();
                    String line = b.codeLines.get(i);
                    d.insertString(start, line.isEmpty() ? " " : line, codeRun());
                    setPara(d, start, paraAttrs(i == 0, i == lines - 1, 0,
                            theme().getFillLight(), monoFamily()));
                }
                break;
            }
            case LIST: {
                for (int i = 0; i < b.rows.size(); i++) {
                    if (i > 0) d.insertString(d.getLength(), "\n", null);
                    int start = d.getLength();
                    insertRuns(d, b.rows.get(i), bodyRun());
                    if (d.getLength() == start) d.insertString(start, " ", bodyRun());
                    setPara(d, start, paraAttrs(i == 0, i == b.rows.size() - 1,
                            theme().getSpaceSm(), null, null));
                }
                break;
            }
            case QUOTE: {
                int blockStart = d.getLength();
                for (int i = 0; i < b.rows.size(); i++) {
                    if (i > 0) d.insertString(d.getLength(), "\n", null);
                    int start = d.getLength();
                    insertRuns(d, b.rows.get(i), bodyRun());
                    if (d.getLength() == start) d.insertString(start, " ", bodyRun());
                    setPara(d, start, paraAttrs(i == 0, i == b.rows.size() - 1,
                            quoteIndent(), null, null));
                }
                quoteRanges.add(new int[]{blockStart, d.getLength()});
                break;
            }
            case HR: {
                int start = d.getLength();
                d.insertString(start, " ", bodyRun());
                setPara(d, start, paraAttrs(true, true, 0, null, null));
                hrRanges.add(new int[]{start, start + 1});
                break;
            }
            default:
                break;
        }
    }

    /** 逐内联段插入文本（零长段跳过；行内码/链接标记叠加到块基础 run 上）。 */
    private void insertRuns(DefaultStyledDocument d, List<Inline> row, SimpleAttributeSet base)
            throws BadLocationException {
        for (Inline in : row) {
            if (in.text.isEmpty()) continue;
            d.insertString(d.getLength(), in.text, runAttrs(base, in));
        }
    }

    /** 基础 run + 内联标记合成（每次新建——主题快照语义，热切后随重渲取新）。 */
    private SimpleAttributeSet runAttrs(SimpleAttributeSet base, Inline in) {
        SimpleAttributeSet a = new SimpleAttributeSet(base);
        if (in.bold) StyleConstants.setBold(a, true);
        if (in.italic) StyleConstants.setItalic(a, true);
        if (in.code) {
            StyleConstants.setFontFamily(a, monoFamily());
            StyleConstants.setForeground(a, codeInk());
            StyleConstants.setBackground(a, theme().getFillLight());
        }
        if (in.link) {
            StyleConstants.setForeground(a, linkInk());
            StyleConstants.setUnderline(a, true);
        }
        return a;
    }

    /** 正文 run：family/size 派生自 fontBase，textRegular。 */
    private SimpleAttributeSet bodyRun() {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setFontFamily(a, theme().getFontBase().getFamily());
        StyleConstants.setFontSize(a, theme().getFontBase().getSize());
        StyleConstants.setForeground(a, theme().getTextRegular());
        return a;
    }

    /** 标题 run：family 派生自 fontBase、字号 +{@link #headingStep} 档、粗体、textPrimary。 */
    private SimpleAttributeSet headingRun(int level) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setFontFamily(a, theme().getFontBase().getFamily());
        StyleConstants.setFontSize(a, theme().getFontBase().getSize() + headingStep(level));
        StyleConstants.setBold(a, true);
        StyleConstants.setForeground(a, theme().getTextPrimary());
        return a;
    }

    /** 代码 run：等宽族（Font.MONOSPACED 常量）、字号取 fontBase 档、textRegular。 */
    private SimpleAttributeSet codeRun() {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setFontFamily(a, monoFamily());
        StyleConstants.setFontSize(a, theme().getFontBase().getSize());
        StyleConstants.setForeground(a, theme().getTextRegular());
        return a;
    }

    /**
     * 段属性组装：首/末段距（spaceSm）、左缩进、段落底色、段字体族（均 token 派生；
     * 未启用项不入集——replace=true 落段时无残留键）。
     *
     * @param first      是否块首段（SpaceAbove）
     * @param last       是否块末段（SpaceBelow）
     * @param leftIndent 左缩进（0 = 不设）
     * @param bg         段落底色（null = 不设）
     * @param family     段字体族（null = 不设）
     * @return 段属性集
     */
    private SimpleAttributeSet paraAttrs(boolean first, boolean last, int leftIndent, Color bg, String family) {
        SimpleAttributeSet p = new SimpleAttributeSet();
        int sp = theme().getSpaceSm();
        if (first) StyleConstants.setSpaceAbove(p, sp);
        if (last) StyleConstants.setSpaceBelow(p, sp);
        if (leftIndent > 0) StyleConstants.setLeftIndent(p, leftIndent);
        if (bg != null) StyleConstants.setBackground(p, bg);
        if (family != null) StyleConstants.setFontFamily(p, family);
        return p;
    }

    /** 段属性落段（replace=true 覆盖继承键）。 */
    private void setPara(DefaultStyledDocument d, int start, SimpleAttributeSet p)
            throws BadLocationException {
        d.setParagraphAttributes(start, d.getLength() - start, p, true);
    }

    // ==================== 公共 API ====================

    /**
     * 设置 markdown 原文并重渲（任意线程可调；非 EDT 内部 invokeLater 落 EDT）。
     * null 视为空串（清空）。
     *
     * @param md markdown 原文
     */
    public void setMarkdown(String md) {
        final String v = md == null ? "" : md;
        if (SwingUtilities.isEventDispatchThread()) {
            setMarkdownOnEdt(v);
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() {
                    setMarkdownOnEdt(v);
                }
            });
        }
    }

    /**
     * EDT 上的设置实现：存原文 → 解析 → 重渲。
     *
     * @param v 归一化后的原文（非 null）
     */
    private void setMarkdownOnEdt(String v) {
        markdown = v;
        parsed = parse(v);
        rerender();
    }

    /**
     * 获取当前 markdown 原文（线程安全读；null 输入归一为空串）。
     *
     * @return 原文
     */
    public String getMarkdown() {
        return markdown;
    }

    /**
     * 顶层块数（标题/段落/代码块/列表组/引用/分隔线各计一；连续列表项合并为一个组块）。
     *
     * @return 块数
     */
    public int getBlockCount() {
        return parsed.size();
    }

    // ==================== 生命周期 ====================

    /**
     * 加入显示层级：恢复主题广播计数（基类幂等重挂监听；dispose 终态后不复活）。
     */
    @Override
    public void addNotify() {
        super.addNotify();
        if (!isDisposed() && !themeBroadcastActive) {
            themeBroadcastActive = true;
            LIVE_THEME_LISTENERS.incrementAndGet();
        }
    }

    /**
     * 出显示层级：摘除主题广播计数（基类移除监听；重挂即恢复）。
     */
    @Override
    public void removeNotify() {
        if (themeBroadcastActive) {
            themeBroadcastActive = false;
            LIVE_THEME_LISTENERS.decrementAndGet();
        }
        super.removeNotify();
    }

    /**
     * 显式销毁钩：终态收口主题广播计数（此后 addNotify 不复活）。
     */
    @Override
    protected void onDispose() {
        if (themeBroadcastActive) {
            themeBroadcastActive = false;
            LIVE_THEME_LISTENERS.decrementAndGet();
        }
        super.onDispose();
    }

    /**
     * 主题切换：原文重放全量重渲（字号/色板/间距 token 全量取新）。
     *
     * @param oldTheme 旧主题
     * @param newTheme 新主题
     */
    @Override
    protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        rerender();
        super.onThemeUpdated(oldTheme, newTheme);
    }

    /** 当前挂载主题广播的实例数（selfCheck ⑦ 包内计数钩子）。 */
    static int themeListenerCount() {
        return LIVE_THEME_LISTENERS.get();
    }

    // ==================== 布局与绘制 ====================

    /**
     * 首选尺寸：内嵌面板首选尺寸（含 spaceSm 内边距），宽度封顶 PREF_MAX_W。
     * <p>已知近似（v1）：宽度封顶只作用于量尺值；未定宽时的首选高按不折行口径
     * 得出，容器定宽布局后随重排精确（JTextPane 流式布局特性，组件不自持缓存）。</p>
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        if (d.width > PREF_MAX_W) d.width = PREF_MAX_W;
        return d;
    }

    /**
     * 自绘：fillBlank 底 + 引用左条（borderBase，落左缩进槽内）+ 分隔线（borderBase，
     * 穿 HR 空段垂直中点）。文本内容由内嵌面板绘制（非透明层叠无遮挡：左条/分隔线
     * 所在像素区无文字内容）。
     *
     * @param g 原始画布
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        g2.setColor(theme().getFillBlank());
        g2.fillRect(0, 0, getWidth(), getHeight());
        paintBlockDecorations(g2);
        g2.dispose();
    }

    /**
     * 块级装饰绘制：引用左条 + 分隔线（几何经 {@code modelToView} 从文档偏移映射）。
     *
     * @param g2 绘制上下文（组件坐标系）
     */
    private void paintBlockDecorations(Graphics2D g2) {
        if (quoteRanges.isEmpty() && hrRanges.isEmpty()) return;
        Insets bi = pane.getInsets();
        int baseX = pane.getX() + bi.left;
        // 引用左条：x = 文本区左缘 + (缩进 - 条宽)/2（条居缩进槽内）
        int barX = baseX + Math.max(0, quoteIndent() - quoteBarW()) / 2;
        g2.setColor(theme().getBorderBase());
        for (int[] r : quoteRanges) {
            Rectangle top = modelRect(r[0]);
            Rectangle bot = modelRect(Math.max(r[0], r[1] - 1));
            if (top == null || bot == null) continue;
            g2.fillRect(barX, top.y, quoteBarW(), bot.y + bot.height - top.y);
        }
        // 分隔线：穿 HR 空段垂直中点，横贯文本区
        for (int[] r : hrRanges) {
            Rectangle rc = modelRect(r[0]);
            if (rc == null) continue;
            int right = getWidth() - (pane.getX() + bi.right);
            g2.fillRect(baseX, rc.y + rc.height / 2, Math.max(0, right - baseX), 1);
        }
    }

    /**
     * 文档偏移 → 视图矩形（越界/未布局返回 null，装饰绘制静默跳过）。
     *
     * @param off 文档偏移
     * @return 视图矩形；不可得返回 null
     */
    private Rectangle modelRect(int off) {
        try {
            return pane.modelToView(off);
        } catch (BadLocationException e) {
            return null;
        }
    }

    // ==================== 自检 ====================

    /**
     * 分组执行一个断言组，异常收集到 failures（组间隔离——一次运行枚举全部失败组）。
     */
    private static void runGroup(final List<String> failures, final String name, final Runnable group) {
        try {
            group.run();
        } catch (Throwable t) {
            failures.add(name + " -> " + t);
        }
    }

    /** 文档全文（自检断言用）。 */
    private static String textOf(JTextPane p) {
        try {
            return p.getStyledDocument().getText(0, p.getStyledDocument().getLength());
        } catch (BadLocationException e) {
            throw new RuntimeException(e);
        }
    }

    /** 文档偏移处的字符属性。 */
    private static AttributeSet charAt(JTextPane p, int off) {
        return p.getStyledDocument().getCharacterElement(off).getAttributes();
    }

    /** 文档偏移处的段落属性。 */
    private static AttributeSet paraAt(JTextPane p, int off) {
        return p.getStyledDocument().getParagraphElement(off).getAttributes();
    }

    /** 在文档中定位子串（找不到即断言失败并给出文档全文）。 */
    private static int offsetOf(JTextPane p, String needle) {
        String t = textOf(p);
        int i = t.indexOf(needle);
        if (i < 0) throw new AssertionError("文档中未找到 \"" + needle + "\", doc=\"" + t.replace("\n", "\\n") + "\"");
        return i;
    }

    /** 离屏渲染（自检绘制级断言共用）。 */
    private static BufferedImage renderOffscreen(AstMarkdown md, int w, int h) {
        md.setSize(w, h);
        md.doLayout();   // 离屏不走布局：显式排布内嵌面板（装饰绘制的 modelToView 依赖）
        BufferedImage img = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        try {
            md.paint(gg);
        } finally {
            gg.dispose();
        }
        return img;
    }

    /** 自检样例（brief ① 原文：7 块 = 标题/段落/代码块/无序组/有序组/引用/HR）。 */
    private static final String SAMPLE =
            "# T\n\ntext **b** `c` [l](u)\n\n```java\ncode\n```\n\n- a\n- b\n\n1. x\n\n> q\n\n---\n";

    /**
     * 自检：brief 断言清单 ①-⑨ 全量（解析计数/清空/内容属性/代码块/引用/主题热切/
     * removeNotify 监听/对比度/边界），另附 ⑩ dispose 终态门（B1 复审教训）、
     * ⑪ 跨线程 setMarkdown 与 ⑫ 离屏绘制。
     */
    @Override
    protected void selfCheck() {
        final List<String> failures = new ArrayList<String>();
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    try {
                        // ① 解析计数：7 块（标题/段落/代码块/无序组/有序组/引用/HR）；getMarkdown 原文相等
                        runGroup(failures, "① 解析计数", new Runnable() {
                            public void run() {
                                AstMarkdown m1 = new AstMarkdown();
                                m1.setMarkdown(SAMPLE);
                                assert m1.getBlockCount() == 7
                                        : "① 应解析为 7 块, got " + m1.getBlockCount();
                                assert SAMPLE.equals(m1.getMarkdown()) : "① getMarkdown 应原文相等";
                                MarkdownDoc d = AstMarkdown.parse(SAMPLE);
                                assert d.size() == 7 : "① 静态 parse 应 7 块, got " + d.size();
                                List<Block> bs = d.blocks();
                                assert bs.get(0).kind == BlockKind.HEADING && bs.get(0).level == 1
                                        : "① 块1 应为 H1, got " + bs.get(0).kind;
                                assert bs.get(1).kind == BlockKind.PARAGRAPH : "① 块2 应为段落";
                                assert bs.get(2).kind == BlockKind.CODE
                                        && bs.get(2).codeLines.equals(Arrays.asList("code"))
                                        : "① 块3 应为代码块, lines=" + bs.get(2).codeLines;
                                assert bs.get(3).kind == BlockKind.LIST && !bs.get(3).ordered
                                        && bs.get(3).rows.size() == 2
                                        : "① 块4 应为无序组(2 项)";
                                assert bs.get(4).kind == BlockKind.LIST && bs.get(4).ordered
                                        && bs.get(4).rows.size() == 1 : "① 块5 应为有序组(1 项)";
                                assert bs.get(5).kind == BlockKind.QUOTE : "① 块6 应为引用";
                                assert bs.get(6).kind == BlockKind.HR : "① 块7 应为分隔线";
                                // 无序标记 "• " / 有序标记 "1. "
                                assert "• ".equals(bs.get(3).rows.get(0).get(0).text)
                                        : "① 无序标记应为 \"• \", got " + bs.get(3).rows.get(0).get(0).text;
                                assert "1. ".equals(bs.get(4).rows.get(0).get(0).text)
                                        : "① 有序标记应为 \"1. \", got " + bs.get(4).rows.get(0).get(0).text;
                            }
                        });

                        // ② setMarkdown(null) 清空：块数归零
                        runGroup(failures, "② null 清空", new Runnable() {
                            public void run() {
                                AstMarkdown m2 = new AstMarkdown();
                                m2.setMarkdown("# x\n\n正文");
                                assert m2.getBlockCount() == 2 : "② 前置：2 块";
                                m2.setMarkdown(null);
                                assert m2.getBlockCount() == 0
                                        : "② null 应清空, got " + m2.getBlockCount();
                                assert "".equals(m2.getMarkdown()) : "② getMarkdown 应为空串";
                            }
                        });

                        // ③ StyledDocument 内容：粗体/行内码底/链接前景/标题字号 > 正文
                        runGroup(failures, "③ 内容属性", new Runnable() {
                            public void run() {
                                AstMarkdown m3 = new AstMarkdown();
                                m3.setMarkdown(SAMPLE);
                                String text = textOf(m3.pane);
                                assert text.contains("text b c l")
                                        : "③ 内联解析后段落应为 \"text b c l\", got " + text.replace("\n", "\\n");
                                int pOff = offsetOf(m3.pane, "text b c l");
                                // 标题：加粗 + textPrimary + 字号 = base+2 > 正文 base
                                AttributeSet hAttr = charAt(m3.pane, 0);
                                assert StyleConstants.isBold(hAttr) : "③ 标题应加粗";
                                assert StyleConstants.getForeground(hAttr).equals(theme().getTextPrimary())
                                        : "③ 标题应为 textPrimary";
                                int baseSize = theme().getFontBase().getSize();
                                assert StyleConstants.getFontSize(hAttr) == baseSize + headingStep(1)
                                        : "③ 标题字号应为 base+2, got " + StyleConstants.getFontSize(hAttr);
                                AttributeSet bodyAttr = charAt(m3.pane, pOff);
                                assert StyleConstants.getFontSize(hAttr) > StyleConstants.getFontSize(bodyAttr)
                                        : "③ 标题字号应 > 正文字号";
                                assert StyleConstants.getForeground(bodyAttr).equals(theme().getTextRegular())
                                        : "③ 正文应为 textRegular";
                                // 粗体段 Bold==true
                                assert StyleConstants.isBold(charAt(m3.pane, pOff + 5)) : "③ **b** 应 Bold";
                                assert !StyleConstants.isBold(charAt(m3.pane, pOff)) : "③ 普通正文不应 Bold";
                                // 行内码：背景==fillLight、前景==codeInk()（primary 对 fillLight AA 派生）
                                AttributeSet cAttr = charAt(m3.pane, pOff + 7);
                                assert StyleConstants.getBackground(cAttr).equals(theme().getFillLight())
                                        : "③ 行内码背景应为 fillLight, got " + StyleConstants.getBackground(cAttr);
                                assert StyleConstants.getForeground(cAttr).equals(codeInk())
                                        : "③ 行内码前景应为 primary(AA 派生), got " + StyleConstants.getForeground(cAttr);
                                // 链接：前景==linkInk()（primary 对 fillBlank AA 派生）+ 下划线
                                AttributeSet lAttr = charAt(m3.pane, pOff + 9);
                                assert StyleConstants.getForeground(lAttr).equals(linkInk())
                                        : "③ 链接前景应为 primary(AA 派生), got " + StyleConstants.getForeground(lAttr);
                                assert StyleConstants.isUnderline(lAttr) : "③ 链接应下划线";
                                // 行内码继承外层强调（终审 N-1）：**粗体 `code` 续** 的 code 段 Bold==true
                                AstMarkdown m3b = new AstMarkdown();
                                m3b.setMarkdown("**粗体 `code` 续**");
                                assert StyleConstants.isBold(charAt(m3b.pane, offsetOf(m3b.pane, "code")))
                                        : "③ **内行内码应继承外层粗体（code 段 Bold==true）";
                            }
                        });

                        // ④ 代码块：段落背景 fillLight、等宽字体（font family 断言）
                        runGroup(failures, "④ 代码块", new Runnable() {
                            public void run() {
                                AstMarkdown m4 = new AstMarkdown();
                                m4.setMarkdown(SAMPLE);
                                int off = offsetOf(m4.pane, "code");
                                AttributeSet pAttr = paraAt(m4.pane, off);
                                assert StyleConstants.getBackground(pAttr).equals(theme().getFillLight())
                                        : "④ 代码块段落背景应为 fillLight, got " + StyleConstants.getBackground(pAttr);
                                assert StyleConstants.getFontFamily(pAttr).equals(monoFamily())
                                        : "④ 代码块段落应为等宽字体, got " + StyleConstants.getFontFamily(pAttr);
                                assert StyleConstants.getFontFamily(charAt(m4.pane, off)).equals(monoFamily())
                                        : "④ 代码块行内也应为等宽字体";
                                assert textOf(m4.pane).indexOf("```") < 0
                                        : "④ 围栏行不应进入文档文本";
                            }
                        });

                        // ⑤ 引用：左缩进 > 0（LeftIndent attribute）
                        runGroup(failures, "⑤ 引用", new Runnable() {
                            public void run() {
                                AstMarkdown m5 = new AstMarkdown();
                                m5.setMarkdown(SAMPLE);
                                int off = offsetOf(m5.pane, "q");
                                float indent = StyleConstants.getLeftIndent(paraAt(m5.pane, off));
                                assert indent == theme().getSpaceMd()
                                        : "⑤ 引用左缩进应为 spaceMd=" + theme().getSpaceMd() + ", got " + indent;
                                assert indent > 0 : "⑤ 引用左缩进应 > 0";
                                assert StyleConstants.getForeground(charAt(m5.pane, off))
                                        .equals(theme().getTextRegular()) : "⑤ 引用文字应为 textRegular";
                                assert m5.quoteRanges.size() == 1
                                        : "⑤ 应记录 1 个引用绘制区间, got " + m5.quoteRanges.size();
                            }
                        });

                        // ⑥ 主题热切：切 element-dark → 前景色已变暗色值；切回（finally）
                        runGroup(failures, "⑥ 主题热切", new Runnable() {
                            public void run() {
                                final AstMarkdown m6 = new AstMarkdown();
                                m6.setMarkdown("# T\n\ntext `c` [l](u)");
                                final String saved = theme().getName();
                                try {
                                    ThemeManager.setCurrent("element-dark");
                                    final Color darkRegular = theme().getTextRegular();
                                    final int off = offsetOf(m6.pane, "text");
                                    AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                        public boolean getAsBoolean() {
                                            return StyleConstants.getForeground(charAt(m6.pane, off)) != null
                                                    && StyleConstants.getForeground(charAt(m6.pane, off)).equals(darkRegular);
                                        }
                                    }, 3000, "⑥ 热切后正文前景应变为暗色 textRegular");
                                    // dark 本达标：链接/行内码墨应等于 primary 原值（派生零损耗）
                                    //（渲染文本为 "text c l"：c=+5、l=+7——标记本身不进文本）
                                    int pOff = offsetOf(m6.pane, "text c l");
                                    assert StyleConstants.getForeground(charAt(m6.pane, pOff + 7))
                                            .equals(theme().getPrimary()) : "⑥ dark 链接墨应等于 primary";
                                    assert StyleConstants.getForeground(charAt(m6.pane, pOff + 5))
                                            .equals(theme().getPrimary()) : "⑥ dark 行内码墨应等于 primary";
                                } finally {
                                    ThemeManager.setCurrent(saved);
                                }
                                final Color savedRegular = theme().getTextRegular();
                                final int off2 = offsetOf(m6.pane, "text");
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() {
                                        return StyleConstants.getForeground(charAt(m6.pane, off2)).equals(savedRegular);
                                    }
                                }, 3000, "⑥ 切回后正文前景应恢复原主题值");
                            }
                        });

                        // ⑦ removeNotify 后主题监听已移除（包内 listenerCount()==0 口径 + 行为等价断言）
                        runGroup(failures, "⑦ removeNotify", new Runnable() {
                            public void run() {
                                final int base = AstMarkdown.themeListenerCount();
                                final AstMarkdown m7 = new AstMarkdown();
                                assert themeListenerCount() == base + 1
                                        : "⑦ 构造期应挂载监听, got " + (themeListenerCount() - base);
                                m7.setMarkdown("# t\n\nbody");
                                JFrame f = new JFrame("AstMarkdown selfCheck ⑦");
                                f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                                f.getContentPane().add(m7);
                                f.setSize(400, 300);
                                f.setVisible(true);
                                try {
                                    final Color before = StyleConstants.getForeground(
                                            charAt(m7.pane, offsetOf(m7.pane, "body")));
                                    f.getContentPane().remove(m7);   // 触发 removeNotify
                                    assert themeListenerCount() == base
                                            : "⑦ removeNotify 应摘除监听, got " + (themeListenerCount() - base);
                                    // 行为等价断言：出层后主题切换不得重渲（前景保持切前主题值）
                                    String saved = theme().getName();
                                    try {
                                        ThemeManager.setCurrent("element-dark");
                                        assert StyleConstants.getForeground(charAt(m7.pane, offsetOf(m7.pane, "body")))
                                                .equals(before) : "⑦ 出层后切主题不得重渲";
                                    } finally {
                                        ThemeManager.setCurrent(saved);
                                    }
                                    // 重挂恢复：监听计数回补 + 热切恢复重渲
                                    f.getContentPane().add(m7);
                                    f.revalidate();
                                    assert themeListenerCount() == base + 1 : "⑦ 重挂应恢复监听";
                                    final Color darkRegular;
                                    try {
                                        ThemeManager.setCurrent("element-dark");
                                        darkRegular = theme().getTextRegular();
                                        AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                            public boolean getAsBoolean() {
                                                return StyleConstants.getForeground(
                                                        charAt(m7.pane, offsetOf(m7.pane, "body"))).equals(darkRegular);
                                            }
                                        }, 3000, "⑦ 重挂后热切应恢复重渲");
                                    } finally {
                                        ThemeManager.setCurrent(saved);
                                    }
                                    m7.dispose();
                                    assert themeListenerCount() == base : "⑦ dispose 应终态摘除监听";
                                    assert m7.isDisposed() : "⑦ dispose 后应终态";
                                } finally {
                                    f.dispose();   // 组内断言失败也必须撤窗（AWT 可见窗会挂起 JVM 退出）
                                }
                            }
                        });

                        // ⑧ 对比度：textPrimary@fillBlank、textRegular@fillLight（代码块）逐对 assertContrast
                        runGroup(failures, "⑧ 对比度", new Runnable() {
                            public void run() {
                                String saved = theme().getName();
                                try {
                                    for (String tn : new String[]{"element-light", "element-dark"}) {
                                        ThemeManager.setCurrent(tn);
                                        assertContrast(theme().getTextPrimary(), theme().getFillBlank(),
                                                tn + " 标题 textPrimary on fillBlank");
                                        assertContrast(theme().getTextRegular(), theme().getFillBlank(),
                                                tn + " 正文 textRegular on fillBlank");
                                        assertContrast(theme().getTextRegular(), theme().getFillLight(),
                                                tn + " 代码块 textRegular on fillLight");
                                        assertContrast(linkInk(), theme().getFillBlank(),
                                                tn + " 链接墨 on fillBlank");
                                        assertContrast(codeInk(), theme().getFillLight(),
                                                tn + " 行内码墨 on fillLight");
                                    }
                                } finally {
                                    ThemeManager.setCurrent(saved);
                                }
                                assert saved.equals(theme().getName()) : "⑧ 矩阵后主题现场应恢复";
                            }
                        });

                        // ⑨ 非法/边界：未闭合围栏/空串/纯空白/未闭合粗体 → 不炸，计数合理
                        runGroup(failures, "⑨ 边界", new Runnable() {
                            public void run() {
                                AstMarkdown m9 = new AstMarkdown();
                                m9.setMarkdown("```");
                                assert m9.getBlockCount() == 1
                                        : "⑨ 未闭合围栏应计 1 个代码块, got " + m9.getBlockCount();
                                m9.setMarkdown("```java\nfoo");
                                assert m9.getBlockCount() == 1 : "⑨ 无尾围栏应计 1 块";
                                String t9 = textOf(m9.pane);
                                assert t9.contains("foo") && t9.indexOf("```") < 0
                                        : "⑨ 围栏内容保留且围栏行不进文本, got " + t9.replace("\n", "\\n");
                                m9.setMarkdown("");
                                assert m9.getBlockCount() == 0 : "⑨ 空串应 0 块";
                                m9.setMarkdown("   \n\t\n  \n");
                                assert m9.getBlockCount() == 0
                                        : "⑨ 纯空白应 0 块, got " + m9.getBlockCount();
                                m9.setMarkdown("**未闭合粗体");
                                assert textOf(m9.pane).contains("**未闭合粗体")
                                        : "⑨ 未闭合粗体应按字面量保留";
                                m9.setMarkdown("###");
                                assert m9.getBlockCount() == 1 : "⑨ 空标题应计 1 块且不炸";
                            }
                        });

                        // ⑩ dispose 终态门（B1 复审教训）：重挂不复活监听；本地渲染语义照常
                        runGroup(failures, "⑩ dispose 终态门", new Runnable() {
                            public void run() {
                                final int base = AstMarkdown.themeListenerCount();
                                final AstMarkdown m10 = new AstMarkdown();
                                m10.setMarkdown("# d\n\nbody10");
                                final Color before = StyleConstants.getForeground(
                                        charAt(m10.pane, offsetOf(m10.pane, "body10")));
                                m10.dispose();
                                assert m10.isDisposed() : "⑩ 前置：已 dispose";
                                assert themeListenerCount() == base : "⑩ dispose 应摘除监听";
                                m10.addNotify();   // 重挂：不得复活全局广播
                                assert themeListenerCount() == base
                                        : "⑩ dispose 后重挂不得复活主题监听, got " + (themeListenerCount() - base);
                                String saved = theme().getName();
                                try {
                                    ThemeManager.setCurrent("element-dark");
                                    assert StyleConstants.getForeground(charAt(m10.pane, offsetOf(m10.pane, "body10")))
                                            .equals(before) : "⑩ 终态后切主题不得重渲";
                                } finally {
                                    ThemeManager.setCurrent(saved);
                                }
                                // Swing 本地语义照常（V1 口径：dispose 是资源收口而非对象失效）
                                m10.setMarkdown("# 改\n\n尾段");
                                assert textOf(m10.pane).contains("尾段") : "⑩ dispose 后 setMarkdown 照常渲染";
                            }
                        });

                        // ⑪ 跨线程 setMarkdown：后台线程调用 → EDT 落地
                        runGroup(failures, "⑪ 跨线程", new Runnable() {
                            public void run() {
                                final AstMarkdown m11 = new AstMarkdown();
                                Thread bg = new Thread(new Runnable() {
                                    public void run() {
                                        m11.setMarkdown("# 跨线程\n\n正文");
                                    }
                                });
                                bg.start();
                                try {
                                    bg.join(5000);
                                } catch (InterruptedException e) {
                                    throw new RuntimeException("⑪ 后台线程 join 被中断", e);
                                }
                                assert !bg.isAlive() : "⑪ 后台 setMarkdown 线程应已结束";
                                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                                    public boolean getAsBoolean() { return m11.getBlockCount() == 2; }
                                }, 3000, "⑪ 跨线程 setMarkdown 应落地 EDT（2 块）");
                            }
                        });

                        // ⑫ 离屏绘制：全语法样例 paint 不炸 + 墨迹存在 + 首选高随内容增长
                        runGroup(failures, "⑫ 离屏绘制", new Runnable() {
                            public void run() {
                                AstMarkdown single = new AstMarkdown();
                                single.setMarkdown("# T");
                                int singleH = single.getPreferredSize().height;
                                AstMarkdown m12 = new AstMarkdown();
                                m12.setMarkdown(SAMPLE);
                                Dimension ps = m12.getPreferredSize();
                                assert ps.height > singleH
                                        : "⑫ 多块内容首选高应 > 单标题, " + ps.height + " vs " + singleH;
                                BufferedImage img = renderOffscreen(m12, Math.max(300, ps.width), ps.height);
                                int ink = 0;
                                for (int y = 0; y < img.getHeight(); y++)
                                    for (int x = 0; x < img.getWidth(); x++)
                                        if (((img.getRGB(x, y) >>> 24) & 0xFF) > 120) ink++;
                                assert ink > 50 : "⑫ 墨迹应存在, ink=" + ink;
                            }
                        });
                    } catch (Throwable t) {
                        err[0] = t;
                    }
                }
            });
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        assert failures.isEmpty() : "AstMarkdown selfCheck 失败组:\n  " + join(failures);
        System.out.println("AstMarkdown self-check OK");
    }

    /** 逐行拼接失败组描述。 */
    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String s : list) sb.append(s).append("\n  ");
        return sb.toString().trim();
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstMarkdown().selfCheck();
    }
}
