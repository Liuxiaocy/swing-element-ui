package org.swelement.ui;

import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/**
 * 条码（Code 128，批二十六）——设备铭牌 / 批次标签 / 追溯码的一维码生成与展示，与
 * {@link AstScanField}（扫码输入）一扫一显成对。纯 Java 手写 Code 128-B 编码
 * （code set B 直印 ASCII 32..126，控制字符经 ShiftA 通道；零第三方依赖承诺不变），
 * 自绘条空 + 人类可读字符（HRI）居中于条码下方。
 * <p>
 * <b>编码</b>：值 → Code128 code set B 符号值（StartB + 数据 + 校验 + Stop）；每符号
 * 11 模块宽（Stop 13），校验 = (StartB 值 + Σ 位值×权重) mod 103——编码表为纯数据，
 * {@link #encode(String)} 包私有可直测（JUnit / selfCheck 同源锚）。
 * <p>
 * <b>绘制</b>：模块宽 X 档（{@link #setModuleWidth(int)}，1-4 px，默认 2）；条高
 * {@link #setBarHeight(int)}（默认 48px）；条色 = textPrimary、空色 = 透明（宿主底即空）；
 * HRI 字体 fontBase + textPrimary（对比度随主题 AA 口径——文字对宿主底走既有 token 保证）；
 * 静区（quiet zone）= 10 模块（GS1 规格）左右各一，计入首选宽度。纯装饰件无交互。
 * <p>
 * <b>首选尺寸</b>：(2×静区 + Σ符号模块数)×X × (条高 + HRI 行高 + 上下边距 spaceSm)。
 * <p>
 * 用法：
 * <pre>
 *   AstBarcode bc = new AstBarcode("LOT-2609-118");
 *   bc.setModuleWidth(2);
 *   bc.setBarHeight(48);
 *   panel.add(bc);                     // 设备铭牌 / 标签打印区
 *   bc.setText("SN-20261007-001");    // 换码重绘
 * </pre>
 * <p>
 * V1 边界：Code 128-B（ASCII 可见字符 + 经 ShiftA 的控制字符）；无 GS1-128 应用标识
 * 解析（FNC1 按普通 StartB 流处理）；无校验关闭项（校验恒出——规格要求）；旋转横排
 * （非水平方向）不做。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstBarcode extends AstDisplayComponent {

    // ==================== Code 128 编码表（纯数据） ====================

    /** Code 128 符号的模块图案（106 符号 × 11 模块；索引 = 符号值 0..105，尾三 = 103 StartA /
     *  104 StartB / 105 StartC；Stop(106) 为 13 模块图案，单列 {@link #STOP_PATTERN}）。
     *  每串 "1"/"0"：1 = 条模块、0 = 空模块。规格 ISO/IEC 15417:2007 附表 B.1。 */
    static final String[] PATTERNS = {
            "11011001100", "11001101100", "11001100110", "10010011000", "10010001100", "10001001100",
            "10011001000", "10011000100", "10001100100", "11001001000", "11001000100", "11000100100",
            "10110011100", "10011011100", "10011001110", "10111001100", "10011101100", "10011100110",
            "11001110010", "11001011100", "11001001110", "11011100100", "11001110100", "11101101110",
            "11101001100", "11100101100", "11100100110", "11101100100", "11100110100", "11100110010",
            "11011011000", "11011000110", "11000110110", "10100011000", "10001011000", "10001000110",
            "10110001000", "10001101000", "10001100010", "11010001000", "11000101000", "11000100010",
            "10110111000", "10110001110", "10001101110", "10111011000", "10111000110", "10001110110",
            "11101110110", "11010001110", "11000101110", "11011101000", "11011100010", "11011101110",
            "11101011000", "11101000110", "11100010110", "11101101000", "11101100010", "11100011010",
            "11101111010", "11001000010", "11110001010", "10100110000", "10100001100", "10010110000",
            "10010000110", "10000101100", "10000100110", "10110010000", "10110000100", "10011010000",
            "10011000010", "10000110100", "10000110010", "11000010010", "11001010000", "11110111010",
            "11000010100", "10001111010", "10100111100", "10010111100", "10010011110", "10111100100",
            "10011110100", "10011110010", "11110100100", "11110010100", "11110010010", "11011011110",
            "11011110110", "11110110110", "10101111000", "10100011110", "10001011110", "10111101000",
            "10111100010", "11110101000", "11110100010", "10111011110", "10111101110", "11101011110",
            "11110101110", "11010000100", "11010010000", "11010011100",
    };

    /** Start A/B/C 符号值。 */
    static final int START_A = 103, START_B = 104, START_C = 105;
    /** Shift A 符号值（code set B 内单字符借道 A）。 */
    static final int SHIFT_A = 98;
    /** Stop 符号值（图案 13 模块）。 */
    static final int STOP = 106;
    /** Stop 的 13 模块图案（附表 B.1 终止符）。 */
    static final String STOP_PATTERN = "1100011101011";

    /** code set B 值域下限（符号值 0..94 ↔ ASCII 32..126）。 */
    static final int SET_B_BASE = 32;

    /**
     * Code 128-B 编码：文本 → 符号值序列（StartB + 数据/ShiftA + 校验 + Stop 不含——
     * 返回的列表以 Stop 值结尾，条空图案经 {@link #patternOf(int)} 取）。
     * <p>
     * 校验 = (StartB + Σ 符号值×(位序，首位=1)) mod 103，插在 Stop 前。
     *
     * @param text 文本（null/空/含非 ASCII-32..126 之外的控制字符经 ShiftA 支持
     *             ASCII 0..31；超出 U+007F 抛 IllegalArgumentException）
     * @return 符号值序列（首=StartB，尾=Stop；含校验位）
     */
    static List<Integer> encode(String text) {
        if (text == null || text.isEmpty()) {
            throw new IllegalArgumentException("text must not be null or empty");
        }
        List<Integer> symbols = new ArrayList<Integer>();
        symbols.add(START_B);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 32 && c <= 126) {
                symbols.add(c - SET_B_BASE);            // code set B 直印
            } else if (c < 32) {
                symbols.add(SHIFT_A);                   // ShiftA + (A 集值 = ASCII + 64)
                symbols.add(c + 64);
            } else {
                throw new IllegalArgumentException(
                        "Code 128-B supports ASCII 0..126 only, got U+" + Integer.toHexString(c)
                                + " at index " + i);
            }
        }
        int checksum = symbols.get(0);                  // StartB 自身权重 1
        for (int i = 1; i < symbols.size(); i++) {
            checksum += symbols.get(i) * i;             // 数据位权重 = 序号（1 起）
        }
        checksum %= 103;
        symbols.add(checksum);
        symbols.add(STOP);
        return symbols;
    }

    /** 符号值 → 条空模块图案（"1"=条 "0"=空；Stop 为 13 模块特例）。 */
    static String patternOf(int symbol) {
        if (symbol == STOP) return STOP_PATTERN;
        if (symbol < 0 || symbol >= PATTERNS.length) {
            throw new IllegalArgumentException("symbol out of range: " + symbol);
        }
        return PATTERNS[symbol];
    }

    // ==================== 组件状态 ====================

    /** 条码文本。 */
    private String text;
    /** 模块宽 X（px，1..4）。 */
    private int moduleWidth = 2;
    /** 条高（px，≥ 16）。 */
    private int barHeight = 48;
    /** 是否绘制 HRI（人类可读字符）。 */
    private boolean showText = true;
    /** 编码缓存（text 变更时重算）。 */
    private List<Integer> symbols;

    /**
     * 构造条码。
     *
     * @param text 条码文本，null/空抛 IllegalArgumentException
     */
    public AstBarcode(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw failConstruction("text must not be null or empty");
        }
        this.text = text;
        try {
            this.symbols = encode(text);   // 超出可编码字符集时在 encode 里抛：构造期抛出要先摘监听
        } catch (RuntimeException e) {
            throw failConstruction(e);
        }
    }

    // ==================== 属性 API ====================

    /**
     * 换码文本（重编码 + 重绘）。
     *
     * @param t 新文本，null/空/超 ASCII 域抛 IllegalArgumentException
     */
    public void setText(String t) {
        if (t == null || t.trim().isEmpty()) {
            throw new IllegalArgumentException("text must not be null or empty");
        }
        if (t.equals(text)) return;
        this.text = t;
        this.symbols = encode(t);
        revalidate();
        repaint();
    }

    /** @return 条码文本 */
    public String getText() { return text; }

    /**
     * 模块宽 X 档（1..4 px；打印质量与尺寸的折中——默认 2）。
     *
     * @param px 模块宽，越界抛 IllegalArgumentException
     */
    public void setModuleWidth(int px) {
        if (px < 1 || px > 4) {
            throw new IllegalArgumentException("moduleWidth must be 1..4, got " + px);
        }
        if (px == moduleWidth) return;
        this.moduleWidth = px;
        revalidate();
        repaint();
    }

    /** @return 模块宽（px） */
    public int getModuleWidth() { return moduleWidth; }

    /**
     * 条高（≥ 16px；默认 48）。
     *
     * @param px 条高，&lt; 16 抛 IllegalArgumentException
     */
    public void setBarHeight(int px) {
        if (px < 16) throw new IllegalArgumentException("barHeight must be >= 16, got " + px);
        if (px == barHeight) return;
        this.barHeight = px;
        revalidate();
        repaint();
    }

    /** @return 条高（px） */
    public int getBarHeight() { return barHeight; }

    /**
     * HRI（人类可读字符）显隐（默认 true）。
     *
     * @param b true 显示
     */
    public void setShowText(boolean b) {
        if (b == showText) return;
        this.showText = b;
        revalidate();
        repaint();
    }

    /** @return HRI 是否显示 */
    public boolean isShowText() { return showText; }

    // ==================== 尺寸 ====================

    /** 总模块数（静区 2×10 + 数据模块和）。 */
    int totalModules() {
        int n = 20;   // 静区（GS1：左右各 10 模块）
        for (int s : symbols) {
            n += patternOf(s).length();
        }
        return n;
    }

    /** 首选尺寸：宽 = 总模块×X；高 = 条高 + HRI 行高（显示时）+ 上下 spaceSm。 */
    @Override
    public Dimension getPreferredSize() {
        Theme t = theme();
        int h = barHeight + 2 * t.getSpaceSm();
        if (showText) {
            FontMetrics fm = getFontMetrics(hriFont());
            h += fm.getHeight() + 2;
        }
        return new Dimension(totalModules() * moduleWidth, h);
    }

    /** HRI 字体（fontBase）。 */
    private Font hriFont() {
        return theme().getFontBase();
    }

    // ==================== 绘制 ====================

    /** 绘制：静区偏移起条空（textPrimary 条 / 透明空）+ HRI 居中。 */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            Theme t = ThemeManager.getCurrent();
            int sm = t.getSpaceSm();
            Color bar = t.getTextPrimary();
            g2.setColor(bar);
            int x = 10 * moduleWidth;   // 左静区
            int y = sm;
            for (int s : symbols) {
                String pat = patternOf(s);
                for (int i = 0; i < pat.length(); i++) {
                    if (pat.charAt(i) == '1') {
                        g2.fillRect(x, y, moduleWidth, barHeight);
                    }
                    x += moduleWidth;
                }
            }
            if (showText) {
                g2.setFont(hriFont());
                g2.setColor(t.getTextPrimary());
                FontMetrics fm = g2.getFontMetrics();
                int tw = fm.stringWidth(text);
                g2.drawString(text, Math.max(0, (getWidth() - tw) / 2),
                        y + barHeight + fm.getAscent() + 2);
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * 导出打印口径 PNG（批四十一）：白底深码固定色（#303133 条 / #FFFFFF 空）——
     * 兑现「打印/导出以浅色为准」V1 边界（屏幕态随主题，深色主题呈反色码）。
     * 含左右静区与 HRI；模块像素 = 当前 moduleWidth。
     *
     * @param out 目标文件（.png），null 抛 IllegalArgumentException
     * @return 目标文件
     * @throws java.io.IOException 写入失败
     */
    public java.io.File exportPng(java.io.File out) throws java.io.IOException {
        if (out == null) throw new IllegalArgumentException("out must not be null");
        javax.imageio.ImageIO.write(renderOffscreen(1), "png", out);
        return out;
    }

    /**
     * 离屏渲染当前条码（W11 导出族）：免临时文件——BufferedImage 直接交打印/报表嵌入。
     * 与 {@link #exportPng} 同一打印口径（白底深码 + 静区 + HRI），同一离屏绘制段。
     *
     * @return 离屏渲染图（TYPE_INT_RGB，尺寸 = 首选尺寸）
     */
    public java.awt.image.BufferedImage toImage() { return toImage(1); }

    /**
     * 指定倍数离屏渲染：模块宽/条高/HRI 字号与整体尺寸同乘 {@code scale}。
     *
     * @param scale 倍数，&ge; 1
     * @return 离屏渲染图（TYPE_INT_RGB）
     * @throws IllegalArgumentException scale &lt; 1
     */
    public java.awt.image.BufferedImage toImage(int scale) {
        if (scale < 1) throw new IllegalArgumentException("scale must be >= 1: " + scale);
        return renderOffscreen(scale);
    }

    /**
     * 内容是否可编码为 Code 128-B：空/null/超出 ASCII 0..126 域返回 false 不抛
     * （包装 {@link #encode} 的 IllegalArgumentException）。
     *
     * @param content 待检内容
     * @return 可编码 true；不可编码 false（不抛）
     */
    public static boolean isEncodable(String content) {
        try {
            encode(content);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 打印口径离屏渲染共用段（W11 导出族抽取）：exportPng 与 toImage 同源——
     * scale=1 时绘制操作与抽取前 exportPng 逐字节一致（重构零行为变化）。
     */
    private java.awt.image.BufferedImage renderOffscreen(int scale) {
        Dimension d = getPreferredSize();
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                Math.max(1, d.width * scale), Math.max(1, d.height * scale),
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g = bi.createGraphics();
        try {
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, bi.getWidth(), bi.getHeight());
            g.setColor(new java.awt.Color(0x30, 0x31, 0x33));
            int x = 10 * moduleWidth * scale;
            for (int s : symbols) {
                String pat = patternOf(s);
                for (int i = 0; i < pat.length(); i++) {
                    if (pat.charAt(i) == '1') {
                        g.fillRect(x, theme().getSpaceSm() * scale, moduleWidth * scale, barHeight * scale);
                    }
                    x += moduleWidth * scale;
                }
            }
            if (showText) {
                Font f = hriFont();
                if (scale != 1) f = f.deriveFont(f.getSize2D() * scale);
                g.setFont(f);
                FontMetrics fm = g.getFontMetrics();
                g.drawString(text, Math.max(0, (bi.getWidth() - fm.stringWidth(text)) / 2),
                        theme().getSpaceSm() * scale + barHeight * scale + fm.getAscent() + 2);
            }
        } finally {
            g.dispose();
        }
        return bi;
    }

    // ==================== 无障碍（M3-14 口径） ====================

    /**
     * 名称钩子：批次三 · 3b C 类写点改钩子（数据派生、每次取用即刷新——AstChart 先例；
     * 旧写点仅构造期执行一次，setText 不刷新缺陷随迁移天然修复）；
     * 名称 = 条码文本（读屏可读码值）。
     */
    @Override
    protected String accessibleName() {
        return text;
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：画布。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.CANVAS;
    }

    // ==================== 自检 ====================

    /**
     * 自检（批二十六）：编码表完整性（106 符号 11 模块 6 元素宽 1..4 + Stop 13 模块 7 元素，
     * 起条终空 / Stop 起终于条）/ 编码锚（"ABC" 手算 StartB+33+34+35+校验+Stop）/
     * 校验模 103 域 / IAE 家族（空文本/超域字符/模块宽越界/条高越界）/ setText 换码 /
     * 首选尺寸公式 / 渲染烟雾（条像素存在 + 静区空白）/ 双主题。EDT 岛。
     */
    protected void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    runSelfCheck();
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstBarcode self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        // ---- ① 编码表完整性 ----
        assert PATTERNS.length == 106 : "106 符号表(值 0..105), got " + PATTERNS.length;
        for (int i = 0; i < PATTERNS.length; i++) {
            String p = PATTERNS[i];
            assert p.length() == 11 : "符号 " + i + " 应 11 模块, got " + p.length();
            assert p.charAt(0) == '1' : "符号 " + i + " 应起于条";
            assert p.charAt(10) == '0' : "符号 " + i + " 应终于空";
            // 6 元素（条空交替 3+3）、每元素宽 1..4；条宽和偶、空宽和奇——ISO 15417 结构性质
            int runs = 1, widest = 1, barSum = 0, spaceSum = 0;
            boolean isBar = true;
            for (int j = 0; j < 11; ) {
                int w = 1;
                while (j + w < 11 && p.charAt(j + w) == p.charAt(j)) w++;
                if (w > widest) widest = w;
                if (isBar) barSum += w; else spaceSum += w;
                isBar = !isBar;
                if (j + w < 11) runs++;
                j += w;
            }
            assert runs == 6 : "符号 " + i + " 应 6 元素, got " + runs;
            assert widest <= 4 : "符号 " + i + " 元素宽须 1..4 模块, got " + widest;
            assert barSum % 2 == 0 && spaceSum % 2 == 1 : "符号 " + i + " 条宽和应偶/空宽和应奇, bars="
                    + barSum + " spaces=" + spaceSum;
        }
        // 文本锚（规格条目例证，防表腐蚀）：'A'＝10100011000（值 33）、'0'＝10011101100（值 16）
        assert "10100011000".equals(PATTERNS[33]) : "符号 33('A') 锚失配";
        assert "10011101100".equals(PATTERNS[16]) : "符号 16('0') 锚失配";
        assert STOP_PATTERN.length() == 13 : "Stop 13 模块";
        assert STOP_PATTERN.charAt(0) == '1' && STOP_PATTERN.charAt(12) == '1' : "Stop 起终于条";
        int stopRuns = 1;   // Stop 独有 7 元素（条起条终，终止条 2 模块）
        for (int j = 1; j < 13; j++) if (STOP_PATTERN.charAt(j) != STOP_PATTERN.charAt(j - 1)) stopRuns++;
        assert stopRuns == 7 : "Stop 应 7 元素, got " + stopRuns;

        // ---- ② 编码锚（手算） ----
        List<Integer> abc = encode("ABC");
        assert abc.size() == 6 : "StartB+3数据+校验+Stop, got " + abc.size();
        assert abc.get(0) == START_B : "首符号 StartB";
        assert abc.get(1) == 'A' - SET_B_BASE && abc.get(2) == 'B' - SET_B_BASE
                && abc.get(3) == 'C' - SET_B_BASE : "code set B 直印 33/34/35";
        // 校验 = (104 + 33×1 + 34×2 + 35×3) mod 103 = (104+33+68+105) mod 103 = 310 mod 103 = 1
        assert abc.get(4) == 1 : "校验位手算锚 1, got " + abc.get(4);
        assert abc.get(5) == STOP : "尾符号 Stop";
        // "1234" 锚：(104 + 17×1 + 18×2 + 19×3 + 20×4) mod 103 = (104+17+36+57+80)=294 mod 103=88
        List<Integer> digits = encode("1234");
        assert digits.size() == 7 && digits.get(5) == 88 : "1234 校验锚 88, got " + digits.get(5);

        // ---- ③ 校验域 + ShiftA ----
        for (String s : new String[]{"A", "LOT-2609-118", "sn 001", "~!@#$%^&*()"}) {
            List<Integer> enc = encode(s);
            int check = enc.get(enc.size() - 2);   // Stop 前
            assert check >= 0 && check <= 102 : "校验须在 0..102, got " + check;
        }
        List<Integer> ctrl = encode("A\u0001B");    // 控制字符经 ShiftA
        assert ctrl.get(2) == SHIFT_A && ctrl.get(3) == '\u0001' + 64
                : "ShiftA 通道（SOH → A 集值 65）, got " + ctrl.get(3);
        boolean threw = false;
        try { encode("中"); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "非 ASCII 字符应 IAE";
        threw = false;
        try { encode(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空文本应 IAE";

        // ---- ④ 组件 API + 尺寸公式 ----
        AstBarcode bc = new AstBarcode("LOT-2609-118");
        assert "LOT-2609-118".equals(bc.getText()) : "getText";
        int modules = bc.totalModules();
        Dimension pref = bc.getPreferredSize();
        assert pref.width == modules * 2 : "默认 X=2 首选宽 = 模块×2, got " + pref.width
                + " vs " + modules * 2;
        bc.setModuleWidth(3);
        assert bc.getPreferredSize().width == modules * 3 : "X=3 首选宽联动";
        threw = false;
        try { bc.setModuleWidth(5); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "模块宽越界 IAE";
        threw = false;
        try { bc.setBarHeight(8); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "条高越界 IAE";
        bc.setShowText(false);
        int hNoText = bc.getPreferredSize().height;
        bc.setShowText(true);
        assert bc.getPreferredSize().height > hNoText : "HRI 显示增高";
        bc.setText("SN-20261007-001");
        assert "SN-20261007-001".equals(bc.getText()) : "换码";

        // ---- ⑤ 渲染烟雾：条像素存在 + 静区空白 + 双主题 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                AstBarcode probe = new AstBarcode("SMOKE-01");
                probe.setSize(probe.getPreferredSize());
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        probe.getWidth(), probe.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = bi.createGraphics();
                try { probe.paint(g); } finally { g.dispose(); }
                int barPx = 0;
                java.awt.Color ink = ThemeManager.getCurrent().getTextPrimary();
                int top = ThemeManager.getCurrent().getSpaceSm();   // 条带自上边距起
                for (int y = top; y < Math.min(top + 8, bi.getHeight()); y++) {
                    for (int x = 0; x < bi.getWidth(); x++) {
                        int px = bi.getRGB(x, y);
                        if (Math.abs(((px >> 16) & 0xFF) - ink.getRed()) < 12
                                && Math.abs(((px >> 8) & 0xFF) - ink.getGreen()) < 12
                                && Math.abs((px & 0xFF) - ink.getBlue()) < 12) barPx++;
                    }
                }
                assert barPx > 40 : tn + " 顶部应有条模块像素, got " + barPx;
                // 左静区 10 模块 × X=2 = 20px 应无墨（前 16px 取样避开边界 AA）
                int quiet = 0;
                for (int y = 0; y < Math.min(8, bi.getHeight()); y++) {
                    for (int x = 0; x < 16; x++) {
                        if (((bi.getRGB(x, y) >>> 24) & 0xFF) == 0) quiet++;
                    }
                }
                assert quiet == 16 * Math.min(8, bi.getHeight()) : tn + " 左静区应全空白";
            }
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        // AccessibleName
        // ---- ⑥ PNG 导出（批四十一）：白底深码 + HRI + 回读像素 ----
        try {
            java.io.File png = java.io.File.createTempFile("swe-barcode", ".png");
            png.deleteOnExit();
            AstBarcode ex = new AstBarcode("PNG-01");
            ex.exportPng(png);
            java.awt.image.BufferedImage back = javax.imageio.ImageIO.read(png);
            assert back != null && back.getWidth() > 50 : "PNG 回读尺寸";
            assert back.getRGB(2, 2) == java.awt.Color.WHITE.getRGB() : "白底（静区）";
            int topPx = theme().getSpaceSm();   // 条带自上边距起（批二十六同型教训）
            boolean darkFound = false;
            for (int y = topPx; y < Math.min(topPx + 8, back.getHeight()) && !darkFound; y++) {
                for (int x = 0; x < back.getWidth(); x++) {
                    if (back.getRGB(x, y) == new java.awt.Color(0x30, 0x31, 0x33).getRGB()) darkFound = true;
                }
            }
            assert darkFound : "PNG 应含深码条像素";
            boolean threwPng = false;
            try { ex.exportPng(null); } catch (IllegalArgumentException e) { threwPng = true; }
            assert threwPng : "null 文件应 IAE";
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        // ---- ⑦ W11 导出族钉：toImage 离屏渲染免临时文件 + isEncodable 边界 ----
        try {
            AstBarcode bcW11 = new AstBarcode("W11-001");
            java.awt.image.BufferedImage img = bcW11.toImage();
            assert img != null && img.getWidth() > 0 && img.getHeight() > 0 : "toImage 非空尺寸";
            java.awt.image.BufferedImage scaled = bcW11.toImage(2);
            assert scaled.getWidth() == img.getWidth() * 2 && scaled.getHeight() == img.getHeight() * 2
                    : "scale 倍数";
            boolean threwScale = false;
            try { bcW11.toImage(0); } catch (IllegalArgumentException e) { threwScale = true; }
            assert threwScale : "toImage(scale<1) 应 IAE";
            assert AstBarcode.isEncodable("W11-001") : "合法内容可编码";
            assert !AstBarcode.isEncodable("") && !AstBarcode.isEncodable(null)
                    : "空/null 不可编码（false 不抛）";
            assert !AstBarcode.isEncodable("含中文") : "超 ASCII 域不可编码（false 不抛）";
            // toImage 与 exportPng 同像素（打印口径同一离屏段）
            java.io.File png11 = java.io.File.createTempFile("swe-barcode-w11", ".png");
            png11.deleteOnExit();
            bcW11.exportPng(png11);
            java.awt.image.BufferedImage fromPng = javax.imageio.ImageIO.read(png11);
            assert fromPng.getWidth() == img.getWidth() && fromPng.getHeight() == img.getHeight()
                    : "toImage 与 exportPng 同尺寸";
            boolean pixEq = true;
            for (int y = 0; y < img.getHeight() && pixEq; y++) {
                for (int x = 0; x < img.getWidth() && pixEq; x++) {
                    if (img.getRGB(x, y) != fromPng.getRGB(x, y)) pixEq = false;
                }
            }
            assert pixEq : "toImage 与 exportPng 逐像素一致";
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        assert "SMOKE-01".equals(new AstBarcode("SMOKE-01")
                .getAccessibleContext().getAccessibleName()) : "AccessibleName = 条码文本";
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstBarcode host = new AstBarcode("SELF-CHECK");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含渲染烟雾的重量级自检显式退出——库内既定口径
    }
}
