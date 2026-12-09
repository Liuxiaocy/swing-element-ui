package org.swelement.ui;

import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstDisplayComponent;

import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 二维码（QR Code Model 2，批二十七）——批次标签 / 追溯铭牌 / 工单卡片的二维码生成与展示，
 * 与 {@link AstBarcode}（一维码）、{@link AstScanField}（扫码输入）构成「一维显 · 二维显 · 扫入」
 * 码制三件套。纯 Java 手写 QR Model 2 编码器（ISO/IEC 18004：字节模式 + Reed-Solomon 纠错 +
 * 8 掩码罚分择优；零第三方依赖承诺不变），自绘暗模块 + 静区。
 * <p>
 * <b>编码域</b>：版本 1..40 全域（批六十一扩容；模块 21..177；v10-L 容 271 字节 /
 * v40-L 容 2953 字节 UTF-8——完整铭牌数据直入一码）；纠错四档 {@link EcLevel}
 * （L≈7% / M≈15% / Q≈25% / H≈30% 可恢复，默认 M）；三模式自选（批六十二）：纯数字 →
 * 数字模式（3.33 位/字符，v1-L 容 41 / v40-L 容 7089），纯 45 字符集 → 字母数字模式
 * （5.5 位/字符，v1-L 容 25 / v40-L 容 4296），其余 → 字节模式（UTF-8）；
 * 版本自选最小可容（同版本取更短位流，模式按位流长度择优）。
 * <p>
 * <b>纠错</b>：GF(256)（本原多项式 0x11D）上的 Reed-Solomon——数据分块逐块生成 EC 码字，
 * 数据 / EC 双交织；块参数（每块 EC 长 × 块数，40 版本 × 4 档）取自 nayuki 参考实现逐值
 * 转录，数据码字与短/长块整分由几何闭式（rawModules）推导——v1..10 与批二十七三源核对手表
 * 全等（selfCheck 断言）。selfCheck 另以四档容量行 40+ 枚外锚（v40 行 2953/2331/1663/1273）+
 * 几何容量不变量（非保留模块数 − 8×总码字 = 剩余位，v1..40 全验）钉死。
 * <p>
 * <b>绘制</b>：暗模块 = textPrimary、亮模块 = 透明（宿主底即亮——深色主题呈反色码，多数
 * 扫码器可读；打印 / 导出建议浅色宿主卡）；静区 = 4 模块（规格下限）左右上下各一，计入
 * 首选尺寸；模块像素 {@link #setModuleWidth(int)}（1..8，默认 4）。纯装饰件无交互。
 * <p>
 * <b>首选尺寸</b>：(模块数 + 2×4 静区) × 模块像素，正方形。
 * <p>
 * 用法：
 * <pre>
 *   AstQrCode qr = new AstQrCode("LOT-2609-118");                  // 默认纠错 M
 *   AstQrCode tag = new AstQrCode("SN-20261007-001", AstQrCode.EcLevel.H);
 *   tag.setModuleWidth(4);                                          // 57 模块 v10 印刷推荐 ≥4px
 *   panel.add(tag);                                                 // 追溯铭牌 / 标签打印区
 *   qr.setText("https://mes.example.com/lot/LOT-2609-118");        // 换码重编码（v 自选联动）
 * </pre>
 * <p>
 * V1 边界：版本 1..40 全域（批六十一清偿）；数字 / 字母数字 / 字节三模式自选（批六十二
 * 清偿——单符号单模式，混合分段最优切分不做，分段收益由模式自选已取大头）；结构化追加 /
 * ECI / FNC1 模式不做；旋转不做；反色码（深色主题）
 * 见绘制节。版本信息（v≥7）与格式信息双拷贝均按规格写入并自检回读。
 * <p>
 * 线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstQrCode extends AstDisplayComponent {

    // ==================== QR Model 2 编码域（纯数据 + 纯函数） ====================

    /** 纠错档（ordinal 0..3 = 块表列序；formatBits 为格式信息 2 位档编码）。 */
    public enum EcLevel {
        /** 低（≈7% 可恢复）。 */
        L(0b01, 7),
        /** 中（≈15% 可恢复，默认）。 */
        M(0b00, 15),
        /** 四分（≈25% 可恢复）。 */
        Q(0b11, 25),
        /** 高（≈30% 可恢复）。 */
        H(0b10, 30);

        /** 格式信息中的 2 位档编码（ISO 18004 表 C.1）。 */
        final int formatBits;
        /** 近似可恢复比例（%），仅展示口径。 */
        final int recoverablePct;

        EcLevel(int formatBits, int recoverablePct) {
            this.formatBits = formatBits;
            this.recoverablePct = recoverablePct;
        }
    }

    /** 版本域：1..10。 */
    static final int MIN_VERSION = 1, MAX_VERSION = 40;
    /** 每版本总码字（数据+EC）：v1..v10。 */
    static final int[] TOTAL_CODEWORDS = { 26, 44, 70, 100, 134, 172, 196, 242, 292, 346 };  // 批二十七手表锚（v1..10），与 rawModules/8 全等——selfCheck ⑦ 断言
    /** 剩余位锚 v1..10（手表）；v11..40 闭式推导复验（v14..20=3、v21..27=4、v28..34=3、v35..40=0）。 */
    static final int[] REMAINDER_BITS = { 0, 7, 7, 7, 7, 7, 0, 0, 0, 0 };

    /**
     * 每块纠错码字数 [档][v-1] 与块数 [档][v-1]（批六十一：nayuki 参考实现 v1..40 逐值
     * 转录）。数据码字 = rawModules(v)/8 − EC×块数；短/长块由总码字按块数整分（短块数据
     * 长 1 码字、在前）。v1..10 与批二十七三源核对手表全等（selfCheck ③ 断言容量行）。
     */
    static final int[][] ECC_PER_BLOCK = {
        { 7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28, 28,
          28, 28, 30, 30, 26, 28, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30 },
        { 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26,
          26, 26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28 },
        { 13, 22, 18, 26, 18, 24, 18, 22, 20, 24, 28, 26, 24, 20, 30, 24, 28, 28, 26, 30,
          28, 30, 30, 30, 30, 28, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30 },
        { 17, 28, 22, 16, 22, 28, 26, 26, 24, 28, 24, 28, 22, 24, 24, 30, 28, 28, 26, 28,
          30, 24, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30 },
    };
    static final int[][] BLOCK_COUNT = {
        { 1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8,
          8, 9, 9, 10, 12, 12, 12, 13, 14, 15, 16, 17, 18, 19, 19, 20, 21, 22, 24, 25 },
        { 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16,
          17, 17, 18, 20, 21, 23, 25, 26, 28, 29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49 },
        { 1, 1, 2, 2, 4, 4, 6, 6, 8, 8, 8, 10, 12, 16, 12, 17, 16, 18, 21, 20,
          23, 23, 25, 27, 29, 34, 34, 35, 38, 40, 43, 45, 48, 51, 53, 56, 59, 62, 65, 68 },
        { 1, 1, 2, 4, 4, 4, 5, 6, 8, 8, 11, 11, 16, 16, 18, 16, 19, 21, 25, 25,
          25, 34, 30, 32, 35, 37, 40, 42, 45, 48, 51, 54, 57, 60, 63, 66, 70, 74, 77, 81 },
    };

    /**
     * 数据区模块总数闭式（nayuki）：v1 基数 (16v+128)v+64；v2+ 扣对齐图案
     * (25n−10)n−55（n = v/7+2 为每向中心数）；v7+ 扣版本信息 36。
     * 外锚：v10=2768（=8×346）、v27=14628（rem 4）、v40=29648（=8×3706，rem 0）。
     */
    static int rawModules(int version) {
        int result = (16 * version + 128) * version + 64;
        if (version >= 2) {
            int numAlign = version / 7 + 2;
            result -= (25 * numAlign - 10) * numAlign - 55;
            if (version >= 7) result -= 36;
        }
        return result;
    }

    // ==================== GF(256)（本原多项式 0x11D） ====================

    static final int[] GF_EXP = new int[512];
    static final int[] GF_LOG = new int[256];
    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            GF_EXP[i] = x;
            GF_LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) x ^= 0x11D;
        }
        for (int i = 255; i < 512; i++) GF_EXP[i] = GF_EXP[i - 255];
    }

    /** GF(256) 乘。 */
    static int gfMul(int a, int b) {
        if (a == 0 || b == 0) return 0;
        return GF_EXP[GF_LOG[a] + GF_LOG[b]];
    }

    /** RS 生成多项式（最高次在前、首一）：Π_{i=0}^{ecLen-1}(x − α^i)。 */
    static int[] rsGenerator(int ecLen) {
        int[] g = {1};
        for (int i = 0; i < ecLen; i++) {
            int[] next = new int[g.length + 1];
            for (int j = 0; j < g.length; j++) {
                next[j] ^= g[j];
                next[j + 1] ^= gfMul(g[j], GF_EXP[i]);
            }
            g = next;
        }
        return g;
    }

    /** RS 编码：数据码字 → EC 码字（综合除法取余，生成元首一时无除法）。 */
    static int[] rsEncode(int[] data, int ecLen) {
        int[] gen = rsGenerator(ecLen);
        int[] rem = new int[ecLen];
        for (int d : data) {
            int factor = d ^ rem[0];
            System.arraycopy(rem, 1, rem, 0, ecLen - 1);
            rem[ecLen - 1] = 0;
            if (factor != 0) {
                for (int i = 0; i < ecLen; i++) {
                    rem[i] ^= gfMul(gen[i + 1], factor);
                }
            }
        }
        return rem;
    }

    // ==================== 编码管线（纯函数，JUnit / selfCheck 同源） ====================

    /** 模式指示：数字 0001 / 字母数字 0010 / 字节 0100。 */
    static final int MODE_NUMERIC = 0b0001, MODE_ALNUM = 0b0010, MODE_BYTE = 0b0100;

    /** 编码产物：版本 / 尺寸 / 档 / 模式 / 掩码 / 交织后全码字 / 模块矩阵（true=暗）。 */
    static final class Symbol {
        final int version;
        final int size;
        final EcLevel level;
        final int mode;
        final int mask;
        final int[] codewords;
        final boolean[][] dark;

        Symbol(int version, int size, EcLevel level, int mode, int mask, int[] codewords,
                boolean[][] dark) {
            this.version = version;
            this.size = size;
            this.level = level;
            this.mode = mode;
            this.mask = mask;
            this.codewords = codewords;
            this.dark = dark;
        }
    }

    /**
     * QR Model 2 编码（三模式自选：数字 / 字母数字 / 字节 UTF-8 + 版本自选 + RS 纠错 +
     * 8 掩码罚分择优）。模式择优：最小可容版本优先，同版本取更短位流（纯数字恒取数字
     * 模式 3.33 位/字符，45 字符集取字母数字 5.5 位/字符，其余字节 8 位/字符）。
     *
     * @param text  文本，null/空抛 IllegalArgumentException
     * @param level 纠错档，null 抛 IllegalArgumentException
     * @return 符号（含模块矩阵）
     * @throws IllegalArgumentException 超 v40-L 容量（2953 字节 / 7089 数字 / 4296 字母数字）时抛
     */
    static Symbol encode(String text, EcLevel level) {
        if (text == null || text.isEmpty()) {
            throw new IllegalArgumentException("text must not be null or empty");
        }
        if (level == null) {
            throw new IllegalArgumentException("level must not be null");
        }
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        boolean numeric = isNumeric(text);
        boolean alnum = isAlphanumeric(text);
        int version = -1;
        int mode = MODE_BYTE;
        long modeBits = 4L + countBits(MIN_VERSION) + 8L * bytes.length;
        for (int v = MIN_VERSION; v <= MAX_VERSION; v++) {
            long dcBits = 8L * dataCodewords(v, level);
            long byteBits = 4L + countBits(v) + 8L * bytes.length;
            long numBits = numeric ? 4L + countBits(v, MODE_NUMERIC) + numericPayloadBits(text) : Long.MAX_VALUE;
            long alnBits = alnum ? 4L + countBits(v, MODE_ALNUM) + alnumPayloadBits(text) : Long.MAX_VALUE;
            if (byteBits <= dcBits || numBits <= dcBits || alnBits <= dcBits) {
                version = v;
                mode = MODE_NUMERIC;
                modeBits = numBits;
                if (alnBits < modeBits) { mode = MODE_ALNUM; modeBits = alnBits; }
                if (byteBits < modeBits) { mode = MODE_BYTE; modeBits = byteBits; }
                break;
            }
        }
        if (version < 0) {
            throw new IllegalArgumentException("text too long: " + bytes.length
                    + " UTF-8 bytes exceeds max capacity 2953 bytes / 7089 digits / 4296 alnum"
                    + " (version 40-L)");
        }
        int cap = 8 * dataCodewords(version, level);
        StringBuilder bits = new StringBuilder(cap);
        if (mode == MODE_NUMERIC) {                                    // 数字模式：3 位→10 位
            appendBits(bits, mode, 4);
            appendBits(bits, text.length(), countBits(version, mode));
            appendNumericBits(bits, text);
        } else if (mode == MODE_ALNUM) {                              // 字母数字：2 字符→11 位
            appendBits(bits, mode, 4);
            appendBits(bits, text.length(), countBits(version, mode));
            appendAlnumBits(bits, text);
        } else {                                                       // 字节模式（UTF-8）
            appendBits(bits, mode, 4);
            appendBits(bits, bytes.length, countBits(version));
            for (byte b : bytes) appendBits(bits, b & 0xFF, 8);
        }
        appendBits(bits, 0, Math.min(4, cap - bits.length()));        // 终止符
        while (bits.length() % 8 != 0) bits.append('0');
        boolean padAlt = false;                                       // 填充 0xEC/0x11 交替
        while (bits.length() < cap) {
            appendBits(bits, padAlt ? 0x11 : 0xEC, 8);
            padAlt = !padAlt;
        }
        // 分块 → RS → 数据/EC 双交织（短块在前：短块数 = 块数 − 总%块数，数据少 1 码字）
        int ecLen = ECC_PER_BLOCK[level.ordinal()][version - 1];
        int nBlocks = BLOCK_COUNT[level.ordinal()][version - 1];
        int total = rawModules(version) / 8;
        int nShort = nBlocks - total % nBlocks;
        int d1 = total / nBlocks - ecLen;
        int n1 = nShort;
        int d2 = d1 + 1;
        int[][] dataBlocks = new int[nBlocks][];
        int[][] ecBlocks = new int[nBlocks][];
        int pos = 0;
        for (int b = 0; b < nBlocks; b++) {
            int dLen = b < n1 ? d1 : d2;
            int[] blk = new int[dLen];
            for (int i = 0; i < dLen; i++) blk[i] = (int) Integer.parseInt(
                    bits.substring(pos + i * 8, pos + i * 8 + 8), 2);
            dataBlocks[b] = blk;
            ecBlocks[b] = rsEncode(blk, ecLen);
            pos += dLen * 8;
        }
        List<Integer> out = new ArrayList<Integer>(total);
        int maxD = Math.max(d1, d2);
        for (int i = 0; i < maxD; i++) {
            for (int b = 0; b < nBlocks; b++) {
                if (i < dataBlocks[b].length) out.add(dataBlocks[b][i]);
            }
        }
        for (int i = 0; i < ecLen; i++) {
            for (int b = 0; b < nBlocks; b++) out.add(ecBlocks[b][i]);
        }
        int[] codewords = new int[out.size()];
        for (int i = 0; i < codewords.length; i++) codewords[i] = out.get(i);
        return buildSymbol(version, level, mode, codewords);
    }

    /** 字节模式字符计数指示位宽（v1..9=8，v10..40=16）。 */
    static int countBits(int version) {
        return countBits(version, MODE_BYTE);
    }

    /** 字符计数指示位宽：数字（v1..9=10，v10..40=12）/ 字母数字（9/13）/ 字节（8/16）。 */
    static int countBits(int version, int mode) {
        if (mode == MODE_NUMERIC) return version <= 9 ? 10 : 12;
        if (mode == MODE_ALNUM) return version <= 9 ? 9 : 13;
        return version <= 9 ? 8 : 16;
    }

    /** 字母数字模式 45 字符集（下标即编码值）。 */
    static final String ALNUM_CHARSET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:";

    /** 纯数字（0-9，非空）判定。 */
    static boolean isNumeric(String text) {
        if (text.isEmpty()) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /** 字母数字 45 字符集判定（含数字；非空）。 */
    static boolean isAlphanumeric(String text) {
        if (text.isEmpty()) return false;
        for (int i = 0; i < text.length(); i++) {
            if (ALNUM_CHARSET.indexOf(text.charAt(i)) < 0) return false;
        }
        return true;
    }

    /** 字母数字模式字符编码值（0..44；非字符集字符抛 IAE）。 */
    static int alnumCode(char c) {
        int idx = ALNUM_CHARSET.indexOf(c);
        if (idx < 0) throw new IllegalArgumentException("not in alnum charset: " + c);
        return idx;
    }

    /** 数字模式有效位长：每组 3 位→10 位，余 2 位→7 位，余 1 位→4 位。 */
    static long numericPayloadBits(String digits) {
        return digits.length() / 3L * 10
                + (digits.length() % 3 == 2 ? 7 : digits.length() % 3 == 1 ? 4 : 0);
    }

    /** 字母数字模式有效位长：每 2 字符→11 位，余 1 字符→6 位。 */
    static long alnumPayloadBits(String text) {
        return text.length() / 2L * 11 + (text.length() % 2) * 6L;
    }

    /** 数字模式位流（3 位十进制一组 → 10 位）。 */
    static void appendNumericBits(StringBuilder bits, String digits) {
        for (int i = 0; i < digits.length(); i += 3) {
            int n = digits.length() - i;
            if (n >= 3) appendBits(bits, Integer.parseInt(digits.substring(i, i + 3)), 10);
            else if (n == 2) appendBits(bits, Integer.parseInt(digits.substring(i, i + 2)), 7);
            else appendBits(bits, digits.charAt(i) - '0', 4);
        }
    }

    /** 字母数字模式位流（2 字符 → 首×45+次 11 位）。 */
    static void appendAlnumBits(StringBuilder bits, String text) {
        for (int i = 0; i + 1 < text.length(); i += 2) {
            appendBits(bits, alnumCode(text.charAt(i)) * 45 + alnumCode(text.charAt(i + 1)), 11);
        }
        if (text.length() % 2 == 1) appendBits(bits, alnumCode(text.charAt(text.length() - 1)), 6);
    }

    /** (版本, 档) 数据码字总数 = 总码字 − EC×块数（几何闭式推导）。 */
    static int dataCodewords(int version, EcLevel level) {
        int lv = level.ordinal();
        return rawModules(version) / 8
                - ECC_PER_BLOCK[lv][version - 1] * BLOCK_COUNT[lv][version - 1];
    }

    /** 字节模式容量（字节）——版本自选的判据。 */
    static int byteCapacity(int version, EcLevel level) {
        return (8 * dataCodewords(version, level) - 4 - countBits(version)) / 8;
    }

    /** 数字模式容量（字符数）：每 10 位 3 字符，余位 ≥7 容 2、≥4 容 1（外锚 v1-L=41、v40-L=7089）。 */
    static int numericCapacity(int version, EcLevel level) {
        long usable = 8L * dataCodewords(version, level) - 4 - countBits(version, MODE_NUMERIC);
        long r = usable % 10;
        return (int) (usable / 10 * 3 + (r >= 7 ? 2 : r >= 4 ? 1 : 0));
    }

    /** 字母数字模式容量（字符数）：每 11 位 2 字符，余位 ≥6 容 1（外锚 v1-L=25、v40-L=4296）。 */
    static int alnumCapacity(int version, EcLevel level) {
        long usable = 8L * dataCodewords(version, level) - 4 - countBits(version, MODE_ALNUM);
        return (int) (usable / 11 * 2 + (usable % 11 >= 6 ? 1 : 0));
    }

    static void appendBits(StringBuilder bits, int value, int n) {
        for (int i = n - 1; i >= 0; i--) {
            bits.append((value >>> i) & 1);
        }
    }

    // ==================== 矩阵构建 ====================

    /**
     * 对齐图案中心（批六十一 v11-40 扩容：nayuki 步长公式——步长向上取偶，
     * v14+ 中心距非均匀；v1-13 与原等距公式逐值一致）。v1 无。
     */
    static int[] alignmentCenters(int version) {
        if (version == 1) return new int[0];
        int numAlign = version / 7 + 2;
        int step = (version * 8 + numAlign * 3 + 5) / (numAlign * 4 - 4) * 2;
        int[] result = new int[numAlign];
        result[0] = 6;
        for (int i = result.length - 1, pos = (17 + 4 * version) - 7; i >= 1; i--, pos -= step)
            result[i] = pos;
        return result;
    }

    /** 功能模块占位（true=保留：寻像+分隔 / 时序 / 对齐 / 格式×2 / 暗模块 / 版本×2）。 */
    static boolean[][] reserveFunction(int version, int size) {
        boolean[][] r = new boolean[size][size];
        for (int top = 0; top < size; top += size - 8) {      // 三个 8×8 角（含分隔环）
            for (int i = 0; i < 8; i++) {
                for (int j = 0; j < 8; j++) {
                    r[top + i][j] = true;
                    r[i][top + j] = true;
                }
            }
        }
        for (int i = 8; i < size - 8; i++) {                  // 时序（行列 6，非角区段）
            r[6][i] = true;
            r[i][6] = true;
        }
        r[size - 8][8] = true;                                // 暗模块（4v+9, 8）
        int[] c = alignmentCenters(version);                  // 对齐（跳过三_finder_角组合）
        int last = c.length > 0 ? c[c.length - 1] : -1;
        for (int rc : c) {
            for (int cc : c) {
                if ((rc == 6 && cc == 6) || (rc == 6 && cc == last) || (rc == last && cc == 6)) continue;
                for (int i = -2; i <= 2; i++) {
                    for (int j = -2; j <= 2; j++) r[rc + i][cc + j] = true;
                }
            }
        }
        for (int i = 0; i < 15; i++) {                        // 格式 ×2（位序见 writeFormat）
            if (i <= 5) { r[8][i] = true; }
            else if (i == 6) { r[8][7] = true; }
            else if (i == 7) { r[8][8] = true; r[7][8] = i == 7 ? r[7][8] : r[7][8]; r[7][8] = true; }
            else if (i == 8) { r[7][8] = true; }
            else { r[14 - i][8] = true; }
            if (i <= 6) { r[size - 1 - i][8] = true; }
            else { r[8][size - 15 + i] = true; }
        }
        if (version >= 7) {                                   // 版本信息 ×2（3×6）
            for (int i = 0; i < 18; i++) {
                r[i / 3][size - 11 + i % 3] = true;
                r[size - 11 + i % 3][i / 3] = true;
            }
        }
        return r;
    }

    /** 8 掩码罚分择优 → 完整符号（含格式 / 版本信息写入）。 */
    static Symbol buildSymbol(int version, EcLevel level, int mode, int[] codewords) {
        int size = 17 + 4 * version;
        boolean[][] reserved = reserveFunction(version, size);
        boolean[][] best = null;
        int bestMask = -1, bestPenalty = Integer.MAX_VALUE;
        for (int m = 0; m < 8; m++) {
            boolean[][] dark = placeData(reserved, size, codewords, m);
            drawFunction(dark, size, version);
            writeFormat(dark, size, formatBits(level, m));
            if (version >= 7) writeVersion(dark, size, versionBits(version));
            int p = penaltyScore(dark);
            if (p < bestPenalty) {
                bestPenalty = p;
                bestMask = m;
                best = dark;
            }
        }
        return new Symbol(version, size, level, mode, bestMask, codewords, best);
    }

    /** 之字形布码（右下起、双列左移、跳时序列、上行/下行交替；含掩码与剩余位补 0）。 */
    static boolean[][] placeData(boolean[][] reserved, int size, int[] codewords, int mask) {
        boolean[][] dark = new boolean[size][size];
        int totalBits = codewords.length * 8;
        int bitIdx = 0;
        boolean upward = true;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right--;
            for (int vert = 0; vert < size; vert++) {
                int row = upward ? size - 1 - vert : vert;
                for (int j = 0; j < 2; j++) {
                    int col = right - j;
                    if (reserved[row][col]) continue;
                    boolean bit = false;
                    if (bitIdx < totalBits) {
                        bit = ((codewords[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1) == 1;
                    }
                    if (maskBit(mask, row, col)) bit = !bit;
                    dark[row][col] = bit;
                    bitIdx++;
                }
            }
            upward = !upward;
        }
        int expected = size * size - countReserved(reserved);
        if (bitIdx != expected) {
            // 算法不变量：布码必须恰好覆盖非保留区，否则生成的二维码是坏的。必须生效，不靠 -ea。
            throw new IllegalStateException("QR 布码未恰好覆盖非保留区, got " + bitIdx + " expected " + expected);
        }
        return dark;
    }

    /** 功能图案绘制（寻像 / 时序 / 对齐 / 暗模块——亮环显式覆写）。 */
    static void drawFunction(boolean[][] dark, int size, int version) {
        drawFinder(dark, 0, 0);
        drawFinder(dark, 0, size - 7);
        drawFinder(dark, size - 7, 0);
        for (int i = 8; i < size - 8; i++) {                  // 时序：偶位暗
            dark[6][i] = i % 2 == 0;
            dark[i][6] = i % 2 == 0;
        }
        int[] c = alignmentCenters(version);
        int last = c.length > 0 ? c[c.length - 1] : -1;
        for (int rc : c) {
            for (int cc : c) {
                if ((rc == 6 && cc == 6) || (rc == 6 && cc == last) || (rc == last && cc == 6)) continue;
                for (int i = -2; i <= 2; i++) {
                    for (int j = -2; j <= 2; j++) {
                        boolean border = i == -2 || i == 2 || j == -2 || j == 2;
                        dark[rc + i][cc + j] = border || (i == 0 && j == 0);
                    }
                }
            }
        }
        dark[size - 8][8] = true;
    }

    /** 寻像图案 7×7（外环暗 / 中环亮 / 3×3 中心暗；分隔环由默认亮承担）。 */
    static void drawFinder(boolean[][] dark, int r0, int c0) {
        for (int i = 0; i < 7; i++) {
            for (int j = 0; j < 7; j++) {
                boolean border = i == 0 || i == 6 || j == 0 || j == 6;
                boolean center = i >= 2 && i <= 4 && j >= 2 && j <= 4;
                dark[r0 + i][c0 + j] = border || center;
            }
        }
    }

    /** 掩码条件（ISO 18004 表 7；i=行 j=列）。 */
    static boolean maskBit(int mask, int i, int j) {
        switch (mask) {
            case 0: return (i + j) % 2 == 0;
            case 1: return i % 2 == 0;
            case 2: return j % 3 == 0;
            case 3: return (i + j) % 3 == 0;
            case 4: return (i / 2 + j / 3) % 2 == 0;
            case 5: return (i * j) % 2 + (i * j) % 3 == 0;
            case 6: return ((i * j) % 2 + (i * j) % 3) % 2 == 0;
            default: return ((i + j) % 2 + (i * j) % 3) % 2 == 0;
        }
    }

    /** 格式信息 15 位 = BCH(15,5)(档2位+掩码3位) ⊕ 0x5412。 */
    static int formatBits(EcLevel level, int mask) {
        int data = (level.formatBits << 3) | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        return ((data << 10) | (rem & 0x3FF)) ^ 0x5412;
    }

    /** 版本信息 18 位 = BCH(18,6)(版本6位)（v≥7）。 */
    static int versionBits(int version) {
        int rem = version;
        for (int i = 0; i < 12; i++) rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
        return (version << 12) | (rem & 0xFFF);
    }

    /** 格式信息双拷贝写入（LSB 先，位序 = 回读序）。 */
    static void writeFormat(boolean[][] dark, int size, int fmt) {
        for (int i = 0; i < 15; i++) {
            boolean b = (fmt >>> i & 1) == 1;
            if (i <= 5) dark[8][i] = b;
            else if (i == 6) dark[8][7] = b;
            else if (i == 7) dark[8][8] = b;
            else if (i == 8) dark[7][8] = b;
            else dark[14 - i][8] = b;
            if (i <= 6) dark[size - 1 - i][8] = b;
            else dark[8][size - 15 + i] = b;
        }
    }

    /** 版本信息双拷贝写入（LSB 先，右上一块 + 左下转置）。 */
    static void writeVersion(boolean[][] dark, int size, int vbits) {
        for (int i = 0; i < 18; i++) {
            boolean b = (vbits >>> i & 1) == 1;
            dark[i / 3][size - 11 + i % 3] = b;
            dark[size - 11 + i % 3][i / 3] = b;
        }
    }

    /** 罚分（N1 同色连 run + N2 2×2 同色 + N3 寻像仿冒 + N4 暗比例，全矩阵）。 */
    static int penaltyScore(boolean[][] dark) {
        int n = dark.length, score = 0;
        int[] line = new int[n];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) line[c] = dark[r][c] ? 1 : 0;
            score += linePenalty(line);
        }
        for (int c = 0; c < n; c++) {
            for (int r = 0; r < n; r++) line[r] = dark[r][c] ? 1 : 0;
            score += linePenalty(line);
        }
        for (int r = 0; r < n - 1; r++) {
            for (int c = 0; c < n - 1; c++) {
                boolean a = dark[r][c];
                if (a == dark[r][c + 1] && a == dark[r + 1][c] && a == dark[r + 1][c + 1]) score += 3;
            }
        }
        int darkCount = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) if (dark[r][c]) darkCount++;
        }
        int k = Math.abs(darkCount * 100 / (n * n) - 50) / 5;
        return score + k * 10;
    }

    /** 行/列罚分：N1 连 run ≥5（3+超出）与 N3 仿冒窗。 */
    static int linePenalty(int[] line) {
        int p = 0, run = 1;
        for (int i = 1; i <= line.length; i++) {
            if (i < line.length && line[i] == line[i - 1]) {
                run++;
            } else {
                if (run >= 5) p += 3 + (run - 5);
                run = 1;
            }
        }
        for (int i = 0; i + 11 <= line.length; i++) {
            boolean m1 = true, m2 = true;
            for (int j = 0; j < 11; j++) {
                int v = line[i + j];
                if (v != ((j == 0 || j == 2 || j == 3 || j == 4 || j == 6) ? 1 : 0)) m1 = false;
                if (v != ((j == 4 || j == 6 || j == 7 || j == 8 || j == 10) ? 1 : 0)) m2 = false;
            }
            if (m1) p += 40;
            if (m2) p += 40;
        }
        return p;
    }

    /** 保留模块计数（几何容量不变量自检用）。 */
    static int countReserved(boolean[][] reserved) {
        int n = 0;
        for (boolean[] row : reserved) {
            for (boolean b : row) if (b) n++;
        }
        return n;
    }

    // ==================== 组件状态 ====================

    /** 二维码文本。 */
    private String text;
    /** 纠错档（默认 M）。 */
    private EcLevel level = EcLevel.M;
    /** 模块像素（1..8，默认 4）。 */
    private int moduleWidth = 4;
    /** 编码产物（text/level 变更时重算）。 */
    private Symbol symbol;

    /**
     * 构造二维码（纠错 M）。
     *
     * @param text 文本，null/空抛 IllegalArgumentException
     */
    public AstQrCode(String text) {
        this(text, EcLevel.M);
    }

    /**
     * 构造二维码（指定纠错档）。
     *
     * @param text  文本，null/空/超容量抛 IllegalArgumentException
     * @param level 纠错档，null 抛 IllegalArgumentException
     */
    public AstQrCode(String text, EcLevel level) {
        if (text == null || text.trim().isEmpty()) {
            throw failConstruction("text must not be null or empty");
        }
        if (level == null) {
            throw failConstruction("level must not be null");
        }
        this.text = text;
        this.level = level;
        try {
            this.symbol = encode(text, level);   // 超容量在 encode 里抛：构造期抛出要先摘监听
        } catch (RuntimeException e) {
            throw failConstruction(e);
        }
    }

    // ==================== 属性 API ====================

    /**
     * 换码文本（重编码 + 重绘；版本自选联动）。
     *
     * @param t 新文本，null/空/超容量抛 IllegalArgumentException
     */
    public void setText(String t) {
        if (t == null || t.trim().isEmpty()) {
            throw new IllegalArgumentException("text must not be null or empty");
        }
        if (t.equals(text)) return;
        this.text = t;
        this.symbol = encode(t, level);
        revalidate();
        repaint();
    }

    /** @return 二维码文本 */
    public String getText() { return text; }

    /**
     * 纠错档（重编码 + 重绘）。
     *
     * @param lv 纠错档，null 抛 IllegalArgumentException
     */
    public void setEcLevel(EcLevel lv) {
        if (lv == null) throw new IllegalArgumentException("level must not be null");
        if (lv == level) return;
        this.level = lv;
        this.symbol = encode(text, lv);
        revalidate();
        repaint();
    }

    /** @return 纠错档 */
    public EcLevel getEcLevel() { return level; }

    /**
     * 模块像素（1..8；默认 4——印刷推荐 ≥4px/模块）。
     *
     * @param px 模块像素，越界抛 IllegalArgumentException
     */
    public void setModuleWidth(int px) {
        if (px < 1 || px > 8) {
            throw new IllegalArgumentException("moduleWidth must be 1..8, got " + px);
        }
        if (px == moduleWidth) return;
        this.moduleWidth = px;
        revalidate();
        repaint();
    }

    /** @return 模块像素 */
    public int getModuleWidth() { return moduleWidth; }

    /** @return 版本（1..10） */
    public int getVersion() { return symbol.version; }

    /** @return 模块边长（21 + 4×(版本−1)） */
    public int getModuleCount() { return symbol.size; }

    /** @return 所选掩码号（0..7，罚分最优） */
    public int getMask() { return symbol.mask; }

    // ==================== 尺寸 ====================

    /** 静区（规格下限 4 模块）。 */
    static final int QUIET_MODULES = 4;

    /** 首选尺寸：(模块数 + 2×静区) × 模块像素，正方形。 */
    @Override
    public Dimension getPreferredSize() {
        int px = (symbol.size + 2 * QUIET_MODULES) * moduleWidth;
        return new Dimension(px, px);
    }

    // ==================== 绘制 ====================

    /** 绘制：静区偏移起逐模块（暗 = textPrimary 填充 / 亮 = 透明——宿主底即亮）。 */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            g2.setColor(ThemeManager.getCurrent().getTextPrimary());
            int off = QUIET_MODULES * moduleWidth;
            boolean[][] dark = symbol.dark;
            for (int r = 0; r < symbol.size; r++) {
                for (int c = 0; c < symbol.size; c++) {
                    if (dark[r][c]) {
                        g2.fillRect(off + c * moduleWidth, off + r * moduleWidth, moduleWidth, moduleWidth);
                    }
                }
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * 导出打印口径 PNG（批四十一）：白底深码固定色（#303133 模块 / #FFFFFF 底）——
     * 兑现「打印/导出以浅色为准」V1 边界（屏幕态随主题，深色主题呈反色码）。
     * 含四周静区；模块像素 = 当前 moduleWidth。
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
     * 离屏渲染当前二维码（W11 导出族）：免临时文件——BufferedImage 直接交打印/报表嵌入。
     * 与 {@link #exportPng} 同一打印口径（白底深码 + 四周静区），同一离屏绘制段。
     *
     * @return 离屏渲染图（TYPE_INT_RGB，方图）
     */
    public java.awt.image.BufferedImage toImage() { return toImage(1); }

    /**
     * 指定倍数离屏渲染：模块像素与整体尺寸同乘 {@code scale}。
     *
     * @param scale 倍数，&ge; 1
     * @return 离屏渲染图（TYPE_INT_RGB，方图）
     * @throws IllegalArgumentException scale &lt; 1
     */
    public java.awt.image.BufferedImage toImage(int scale) {
        if (scale < 1) throw new IllegalArgumentException("scale must be >= 1: " + scale);
        return renderOffscreen(scale);
    }

    /**
     * 内容是否可编码：空/null/超容量（v40-L 2953 字节）返回 false 不抛
     * （以容量最宽的 L 档包装 {@link #encode} 的 IllegalArgumentException——
     * 「是否存在可编码档位」口径）。
     *
     * @param content 待检内容
     * @return 可编码 true；不可编码 false（不抛）
     */
    public static boolean canEncode(String content) {
        try {
            encode(content, EcLevel.L);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 内容所需最小版本查询（W16-T4）：按 {@link #encode} 同款「版本容量搜索循环」
     * （v1..40 逐档容量拟合）返回容纳 {@code content} 的最小版本（1..40），版本容量依赖
     * <b>入参纠错档 + 模式</b>（纯数字/字母数字/字节三模式择优判据与 encode 一致）。
     * <p><b>与 {@link #canEncode} 的口径差（javadoc 写死）</b>：canEncode 恒以容量最宽的
     * L 档判定「是否存在可编码档位」，本方法以<b>入参 EC 档</b>精确判定——同内容两口径可
     * 不同（W16-T5 勘误：原例「280 字节 → (·,1)=−1」数值失实——280B 字节模式 M 档实容
     * v12；−1 案例应为 2953 字节（v40-L 满载）：{@code requiredVersion(·, 0)}=40 而
     * {@code requiredVersion(·, 1)}=−1、canEncode=true——与自检钉一致）。
     * <p>超容量（v40 该档不容）返回 <b>−1 不抛</b>（查询语义，与 canEncode false 不抛
     * 同族）；content null/空 或 ecLevel 非 0..3 抛 IllegalArgumentException。
     *
     * @param content 待检内容（null/空抛 IllegalArgumentException）
     * @param ecLevel 纠错档（{@link EcLevel} ordinal：0=L、1=M、2=Q、3=H；越界抛
     *                IllegalArgumentException）
     * @return 容纳内容的最小版本（1..40）；超容量 −1
     * @throws IllegalArgumentException content null/空或 ecLevel 越界
     */
    public static int requiredVersion(String content, int ecLevel) {
        if (content == null || content.isEmpty()) {
            throw new IllegalArgumentException("content must not be null or empty");
        }
        if (ecLevel < 0 || ecLevel >= EcLevel.values().length) {
            throw new IllegalArgumentException("ecLevel must be 0..3 (EcLevel ordinal), got " + ecLevel);
        }
        EcLevel level = EcLevel.values()[ecLevel];
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        boolean numeric = isNumeric(content);
        boolean alnum = isAlphanumeric(content);
        for (int v = MIN_VERSION; v <= MAX_VERSION; v++) {
            long dcBits = 8L * dataCodewords(v, level);
            long byteBits = 4L + countBits(v) + 8L * bytes.length;
            long numBits = numeric ? 4L + countBits(v, MODE_NUMERIC) + numericPayloadBits(content)
                    : Long.MAX_VALUE;
            long alnBits = alnum ? 4L + countBits(v, MODE_ALNUM) + alnumPayloadBits(content)
                    : Long.MAX_VALUE;
            if (byteBits <= dcBits || numBits <= dcBits || alnBits <= dcBits) {
                return v;   // 与 encode 版本自选循环同判据：任一适用模式容量拟合即最小版本
            }
        }
        return -1;   // v40 该档仍不容（超容量）——查询口返回 -1 不抛
    }

    /**
     * 打印口径离屏渲染共用段（W11 导出族抽取）：exportPng 与 toImage 同源——
     * scale=1 时绘制操作与抽取前 exportPng 逐字节一致（重构零行为变化）。
     */
    private java.awt.image.BufferedImage renderOffscreen(int scale) {
        int px = (symbol.size + 2 * QUIET_MODULES) * moduleWidth * scale;
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                Math.max(1, px), Math.max(1, px), java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g = bi.createGraphics();
        try {
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, px, px);
            g.setColor(new java.awt.Color(0x30, 0x31, 0x33));
            int mw = moduleWidth * scale;
            int off = QUIET_MODULES * mw;
            for (int r = 0; r < symbol.size; r++) {
                for (int c = 0; c < symbol.size; c++) {
                    if (symbol.dark[r][c]) {
                        g.fillRect(off + c * mw, off + r * mw, mw, mw);
                    }
                }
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
     * 名称 = 二维码文本（读屏可读码值）。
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
     * 自检（批二十七建、批六十一扩 v1..40）：GF/RS（本原多项式锚 + Thonky 名向量 + 伴随式零
     * 性质）/ 块参数推导不变量（Σ(块总)=总码字、四档容量行 40+ 外锚含 v40 行 2953/2331/1663/1273）
     * / 版本自选与 IAE / 格式·版本 BCH（M/0=0x5412、
     * v7=0x07C94 + 余式性质）/ 矩阵结构（寻像 / 时序 / 对齐 / 暗模块 / 双拷贝回读）/ 几何容量
     * 不变量 / 布码回读往返 / 掩码罚分最优 / 组件 API + 双主题渲染烟雾。EDT 岛。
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
        System.out.println("AstQrCode self-check OK");
    }

    /** 自检主体（EDT）。 */
    private void runSelfCheck() {
        // ---- ① GF(256)：本原多项式 0x11D 锚 + 对数互逆 ----
        assert GF_EXP[0] == 1 && GF_EXP[1] == 2 : "α^0=1, α^1=2";
        assert GF_EXP[8] == 0x1D : "α^8 = 0x1D（0x11D: x^8 ≡ x^4+x^3+x^2+1）, got " + GF_EXP[8];
        assert GF_EXP[255] == 1 : "α^255 = 1（循环群阶 255）";
        for (int i = 0; i < 255; i++) {
            assert GF_EXP[i + 255] == GF_EXP[i] : "512 表环绕";
            assert GF_EXP[GF_LOG[i == 0 ? 1 : i]] != 0 : "log/exp 互为反函数";
        }
        for (int v = 1; v < 256; v += 37) {
            for (int w = 1; w < 256; w += 53) {
                assert gfMul(v, w) == gfMul(w, v) : "GF 乘交换律";
            }
        }

        // ---- ② RS：Thonky 名向量（"01234567" v1-M 数据）+ 伴随式零性质 ----
        int[] thonkyData = {0x10, 0x20, 0x0C, 0x56, 0x61, 0x80,
                0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11};
        int[] thonkyEc = rsEncode(thonkyData, 10);
        int[] thonkyExpect = {0xA5, 0x24, 0xD4, 0xC1, 0xED, 0x36, 0xC7, 0x87, 0x2C, 0x55};
        for (int i = 0; i < 10; i++) {
            assert thonkyEc[i] == thonkyExpect[i] : "Thonky RS 锚 " + i + ": "
                    + Integer.toHexString(thonkyEc[i]) + " vs " + Integer.toHexString(thonkyExpect[i]);
        }
        int[][] syndromeInputs = {
                {0x11, 0x22, 0x33}, {0x10, 0x20, 0x0C, 0x56, 0x61, 0x80},
                {0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C}};
        int[] syndromeEcLens = {7, 10, 26};
        for (int t = 0; t < syndromeInputs.length; t++) {
            int[] data = syndromeInputs[t], ecLen2 = null;
            int ecLen = syndromeEcLens[t];
            int[] ec = rsEncode(data, ecLen);
            // 伴随式：C(x) = Σ codeword_i x^(n-1-i) 在 α^0..α^(ecLen-1) 处全零
            int[] full = new int[data.length + ecLen];
            System.arraycopy(data, 0, full, 0, data.length);
            System.arraycopy(ec, 0, full, data.length, ecLen);
            for (int i = 0; i < ecLen; i++) {
                int eval = 0;
                for (int c : full) eval = gfMul(eval, GF_EXP[i]) ^ c;
                assert eval == 0 : "伴随式 S_" + i + " 应为零（RS 生成多项式根性质）, got " + eval;
            }
        }

        // ---- ③ 块参数推导不变量 + 四档容量行外锚（v1..10 手表 40 枚、v11/v40 行锚） ----
        int[] capL = {17, 32, 53, 78, 106, 134, 154, 192, 230, 271};
        int[] capM = {14, 26, 42, 62, 84, 106, 122, 152, 180, 213};
        int[] capQ = {11, 20, 32, 46, 60, 74, 86, 108, 130, 151};
        // v9-H=98：批六十一外锚纠偏——批二十七手表 v9-H 数据码字每块少记 2（10/11 应为 12/13），
        // 旧值 82 会令容量行在 v8(84)→v9 处倒挂，nayuki 行（EC=24、块 8、数据 100）为真。
        int[] capH = {7, 14, 24, 34, 44, 58, 64, 84, 98, 119};
        for (int v = MIN_VERSION; v <= MAX_VERSION; v++) {
            for (EcLevel lv : EcLevel.values()) {
                int ecLen = ECC_PER_BLOCK[lv.ordinal()][v - 1];
                int nBlocks = BLOCK_COUNT[lv.ordinal()][v - 1];
                int total = rawModules(v) / 8;
                int nShort = nBlocks - total % nBlocks;
                int shortLen = total / nBlocks - ecLen;
                assert ecLen > 0 && nBlocks > 0 && shortLen > 0
                        : "v" + v + "-" + lv + " EC/块数/短块数据均须为正";
                assert nShort * (shortLen + ecLen) + (nBlocks - nShort) * (shortLen + 1 + ecLen)
                        == total : "v" + v + "-" + lv + " Σ(块总码字) 应 = " + total;
            }
            if (v <= 10) {
                assert byteCapacity(v, EcLevel.L) == capL[v - 1]
                        : "v" + v + "-L 容量锚 " + capL[v - 1] + ", got " + byteCapacity(v, EcLevel.L);
                assert byteCapacity(v, EcLevel.M) == capM[v - 1]
                        : "v" + v + "-M 容量锚 " + capM[v - 1] + ", got " + byteCapacity(v, EcLevel.M);
                assert byteCapacity(v, EcLevel.Q) == capQ[v - 1]
                        : "v" + v + "-Q 容量锚 " + capQ[v - 1] + ", got " + byteCapacity(v, EcLevel.Q);
                assert byteCapacity(v, EcLevel.H) == capH[v - 1]
                        : "v" + v + "-H 容量锚 " + capH[v - 1] + ", got " + byteCapacity(v, EcLevel.H);
            }
        }
        assert byteCapacity(11, EcLevel.L) == 321 && byteCapacity(11, EcLevel.M) == 251
                && byteCapacity(11, EcLevel.Q) == 177 && byteCapacity(11, EcLevel.H) == 137
                : "v11 四档容量行锚 321/251/177/137（H 数据码字 140 = 404 − 24×11）";
        assert byteCapacity(40, EcLevel.L) == 2953 && byteCapacity(40, EcLevel.M) == 2331
                && byteCapacity(40, EcLevel.Q) == 1663 && byteCapacity(40, EcLevel.H) == 1273
                : "v40 四档容量行锚（QR 字节容量天花板）";
        assert byteCapacity(13, EcLevel.M) == 331 : "v13-M 容量锚 331";
        assert byteCapacity(25, EcLevel.L) == 1273 : "v25-L 容量锚 1273";

        // ---- ④ 版本自选 + IAE 家族 ----
        assert encode("HELLO", EcLevel.M).version == 1 : "5 字节 → v1-M";
        assert encode("LOT-2609-118", EcLevel.M).version == 1 : "12 字节 → v1-M（容 14）";
        assert encode("abcdefghij1234!", EcLevel.M).version == 2 : "15 字节非字符集 → v2-M（v1-M=14 恰不容）";
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 271; i++) big.append('x');
        assert encode(big.toString(), EcLevel.L).version == 10 : "271 字节 → v10-L 满载";
        assert encode(big.toString() + "x", EcLevel.L).version == 11
                : "272 字节 → v11-L（批六十一扩容后跨界升版而非 IAE）";
        boolean threw = false;
        threw = false;
        try { encode("", EcLevel.M); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空文本应 IAE";
        threw = false;
        try { encode("x", null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 档应 IAE";
        // 批六十一 v40 满载（177×177 全域顶点）
        StringBuilder huge = new StringBuilder();
        for (int i = 0; i < 2953; i++) huge.append('x');
        Symbol s40 = encode(huge.toString(), EcLevel.L);
        assert s40.version == 40 && s40.size == 177 : "2953 字节 → v40-L 满载 177×177";
        assert s40.codewords.length == 3706 : "v40 总码字 3706, got " + s40.codewords.length;
        threw = false;
        try { encode(huge.toString() + "x", EcLevel.L); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "2954 字节应 IAE（超 v40-L）";
        // 中文 UTF-8 字节数口径
        assert encode("批次-2609", EcLevel.M).version >= 1 : "UTF-8 中文按字节数计";

        // ---- ⑨ 三模式自选（批六十二）：判定 / 位长 / 容量行 / 择优锚 ----
        assert isNumeric("0123456789") && !isNumeric("123a") : "纯数字判定";
        assert isAlphanumeric("HELLO WORLD 09") && !isAlphanumeric("hello") && !isAlphanumeric("批次")
                : "45 字符集判定（大小写敏感）";
        assert alnumCode('0') == 0 && alnumCode('9') == 9 && alnumCode('A') == 10
                && alnumCode('Z') == 35 && alnumCode(' ') == 36 && alnumCode(':') == 44
                : "字母数字编码值锚（0/9/A/Z/空格/冒号）";
        assert numericPayloadBits("123456") == 20 && numericPayloadBits("12") == 7
                && numericPayloadBits("1") == 4 : "数字位长 3→10 / 2→7 / 1→4";
        assert alnumPayloadBits("AB") == 11 && alnumPayloadBits("A") == 6 : "字母数字位长 2→11 / 1→6";
        assert countBits(9, MODE_NUMERIC) == 10 && countBits(10, MODE_NUMERIC) == 12
                && countBits(9, MODE_ALNUM) == 9 && countBits(10, MODE_ALNUM) == 13
                && countBits(9, MODE_BYTE) == 8 && countBits(10, MODE_BYTE) == 16
                : "三模式计数位宽 v9/v10 边界";
        int[] numCap1 = {41, 34, 27, 17};
        int[] alnCap1 = {25, 20, 16, 10};
        for (EcLevel lv : EcLevel.values()) {
            assert numericCapacity(1, lv) == numCap1[lv.ordinal()] : "v1 数字容量行 " + lv;
            assert alnumCapacity(1, lv) == alnCap1[lv.ordinal()] : "v1 字母数字容量行 " + lv;
        }
        assert numericCapacity(40, EcLevel.L) == 7089 && numericCapacity(40, EcLevel.M) == 5596
                && numericCapacity(40, EcLevel.Q) == 3993 && numericCapacity(40, EcLevel.H) == 3057
                : "v40 数字容量行 7089/5596/3993/3057";
        assert alnumCapacity(40, EcLevel.L) == 4296 && alnumCapacity(40, EcLevel.M) == 3391
                && alnumCapacity(40, EcLevel.Q) == 2420 && alnumCapacity(40, EcLevel.H) == 1852
                : "v40 字母数字容量行 4296/3391/2420/1852";
        Symbol n1s = encode("0123456789", EcLevel.M);
        assert n1s.mode == MODE_NUMERIC && n1s.version == 1 : "纯数字 → 数字模式 v1";
        Symbol a1s = encode("HELLO WORLD 09", EcLevel.M);
        assert a1s.mode == MODE_ALNUM && a1s.version == 1 : "45 字符集 → 字母数字 v1";
        assert encode("批次-2609", EcLevel.M).mode == MODE_BYTE : "中文 → 字节模式";
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < 34; i++) digits.append((char) ('0' + i % 10));
        assert encode(digits.toString(), EcLevel.M).mode == MODE_NUMERIC
                && encode(digits.toString(), EcLevel.M).version == 1 : "34 数字 → v1-M 数字满载";
        assert encode(digits.toString() + "5", EcLevel.M).version == 2 : "35 数字 → v2-M 跃迁";
        // 位流构造抽样：数字 "123456" → 0011 110100 + 待校位组
        StringBuilder nb = new StringBuilder();
        appendNumericBits(nb, "123456");
        assert nb.length() == 20 && nb.substring(0, 10).equals("0001111011") : "数字组 123 → 10 位";
        StringBuilder ab = new StringBuilder();
        appendAlnumBits(ab, "AB");
        assert ab.length() == 11 && Integer.parseInt(ab.substring(0, 11), 2) == 10 * 45 + 11
                : "字母数字组 AB → 461";

        // ---- ⑤ 格式 / 版本 BCH ----
        assert formatBits(EcLevel.M, 0) == 0x5412 : "M/0 格式锚 0x5412, got "
                + Integer.toHexString(formatBits(EcLevel.M, 0));
        assert versionBits(7) == 0x07C94 : "v7 版本锚 0x07C94, got "
                + Integer.toHexString(versionBits(7));
        for (int lv = 0; lv < 4; lv++) {
            for (int m = 0; m < 8; m++) {
                int fmt = formatBits(EcLevel.values()[lv], m);
                int unmasked = fmt ^ 0x5412;
                int data = unmasked >>> 10;
                int rem = unmasked & 0x3FF;
                int chk = data;
                for (int i = 0; i < 10; i++) chk = (chk << 1) ^ ((chk >>> 9) * 0x537);
                assert (chk & 0x3FF) == rem : "格式 BCH 余式性质 lv=" + lv + " m=" + m;
                assert (data >>> 3) == EcLevel.values()[lv].formatBits && (data & 7) == m
                        : "格式数据位回读";
            }
        }

        // ---- ⑥ 矩阵结构（v1 短码 + v8 长码触发版本信息） ----
        Symbol s1 = encode("LOT-2609-118", EcLevel.M);
        boolean[][] d1 = s1.dark;
        int n1 = s1.size;
        assert n1 == 21 : "v1 尺寸 21, got " + n1;
        for (int r = 0; r < 7; r++) {                            // 寻像三角形状精确
            for (int c = 0; c < 7; c++) {
                boolean border = r == 0 || r == 6 || c == 0 || c == 6;
                boolean center = r >= 2 && r <= 4 && c >= 2 && c <= 4;
                boolean expect = border || center;
                assert d1[r][c] == expect : "TL 寻像 (" + r + "," + c + ")";
                assert d1[r][n1 - 7 + c] == expect : "TR 寻像 (" + r + "," + c + ")";
                assert d1[n1 - 7 + r][c] == expect : "BL 寻像 (" + r + "," + c + ")";
            }
        }
        for (int i = 0; i <= 7; i++) {                            // 分隔环全亮
            assert !d1[7][i] && !d1[i][7] : "TL 分隔环";
            assert !d1[7][n1 - 1 - i] && !d1[i][n1 - 8] : "TR 分隔环";
            assert !d1[n1 - 8][i] && !d1[n1 - 1 - i][7] : "BL 分隔环";
        }
        for (int i = 8; i < n1 - 8; i++) {                        // 时序偶位暗
            assert d1[6][i] == (i % 2 == 0) : "横向时序 " + i;
            assert d1[i][6] == (i % 2 == 0) : "纵向时序 " + i;
        }
        assert d1[n1 - 8][8] : "暗模块 (size-8, 8)";
        int fmt1 = readFormatCopy1(d1), fmt2 = readFormatCopy2(d1, n1);
        assert fmt1 == fmt2 && fmt1 == formatBits(EcLevel.M, s1.mask)
                : "格式双拷贝回读一致 (" + Integer.toHexString(fmt1) + "/"
                + Integer.toHexString(fmt2) + ")";

        Symbol s8 = encode(big.substring(0, 160).toString(), EcLevel.L);   // 160B → v8-L（192）
        assert s8.version == 8 && s8.size == 49 : "160 字节 → v8-L";
        assert readVersionCopy1(s8.dark, 49) == readVersionCopy2(s8.dark, 49)
                && readVersionCopy1(s8.dark, 49) == versionBits(8) : "版本信息双拷贝回读";
        int[] centers8 = alignmentCenters(8);
        assert centers8[0] == 6 && centers8[1] == 24 && centers8[2] == 42 : "v8 对齐中心 6/24/42";
        int alignCount = 0;
        for (int rc : centers8) {
            for (int cc : centers8) {
                if (rc == 6 && cc == 6 || rc == 6 && cc == 42 || rc == 42 && cc == 6) continue;
                alignCount++;
                for (int i = -2; i <= 2; i++) {
                    for (int j = -2; j <= 2; j++) {
                        boolean border = i == -2 || i == 2 || j == -2 || j == 2;
                        assert s8.dark[rc + i][cc + j] == (border || (i == 0 && j == 0))
                                : "对齐图案 (" + (rc + i) + "," + (cc + j) + ")";
                    }
                }
            }
        }
        assert alignCount == 6 : "v8 对齐图案 6 枚（跳三 finder 角）, got " + alignCount;
        // v16 起步长非均匀（nayuki 取偶步长：等距公式会误得 28/51）；v40 每向 7 中心
        int[] c16 = alignmentCenters(16);
        assert c16.length == 4 && c16[0] == 6 && c16[1] == 26 && c16[2] == 50 && c16[3] == 74
                : "v16 对齐中心 [6,26,50,74], got " + java.util.Arrays.toString(c16);
        int[] c40 = alignmentCenters(40);
        assert c40.length == 7 && c40[0] == 6 && c40[3] == 86 && c40[6] == 170
                : "v40 对齐中心 [6,30,58,86,114,142,170], got " + java.util.Arrays.toString(c40);

        // ---- ⑦ 几何容量不变量（v1..v40 全版本：矩阵清点 vs 闭式推导交叉验证） ----
        for (int v = MIN_VERSION; v <= MAX_VERSION; v++) {
            int size = 17 + 4 * v;
            boolean[][] resv = reserveFunction(v, size);
            int capacity = size * size - countReserved(resv);
            assert capacity - 8 * (rawModules(v) / 8) == rawModules(v) % 8
                    : "v" + v + " 几何容量不变量: " + capacity + " vs " + rawModules(v);
            if (v <= 10) {
                assert rawModules(v) / 8 == TOTAL_CODEWORDS[v - 1]
                        : "v" + v + " 总码字手表锚 " + TOTAL_CODEWORDS[v - 1];
                assert rawModules(v) % 8 == REMAINDER_BITS[v - 1] : "v" + v + " 剩余位手表锚";
            }
        }
        assert rawModules(14) % 8 == 3 && rawModules(21) % 8 == 4 && rawModules(28) % 8 == 3
                && rawModules(35) % 8 == 0 && rawModules(40) % 8 == 0
                : "v11..40 剩余位段界锚（v14..20=3、v21..27=4、v28..34=3、v35..40=0）";

        // ---- ⑧ 布码回读往返（之字形 + 反掩码 == 原码字流） ----
        Symbol[] roundtrips = {s1, s8, s40, encode("SN-20261007-001", EcLevel.H),
                encode("批次-2609 中文混合 UTF-8", EcLevel.Q)};
        for (Symbol s : roundtrips) {
            boolean[][] resv = reserveFunction(s.version, s.size);
            List<Integer> back = new ArrayList<Integer>();
            int bitIdx = 0;
            int curByte = 0;
            boolean upward = true;
            for (int right = s.size - 1; right >= 1; right -= 2) {
                if (right == 6) right--;
                for (int vert = 0; vert < s.size; vert++) {
                    int row = upward ? s.size - 1 - vert : vert;
                    for (int j = 0; j < 2; j++) {
                        int col = right - j;
                        if (resv[row][col]) continue;
                        boolean bit = s.dark[row][col] ^ maskBit(s.mask, row, col);
                        if (bitIdx < s.codewords.length * 8) {
                            curByte = (curByte << 1) | (bit ? 1 : 0);
                            if ((bitIdx & 7) == 7) {
                                back.add(curByte);
                                curByte = 0;
                            }
                        }
                        bitIdx++;
                    }
                }
                upward = !upward;
            }
            assert bitIdx == s.size * s.size - countReserved(resv) : "回读覆盖非保留区";
            assert back.size() == s.codewords.length : "回读码字数, got " + back.size();
            for (int i = 0; i < back.size(); i++) {
                assert back.get(i) == s.codewords[i] : "回读码字 " + i + ": "
                        + Integer.toHexString(back.get(i)) + " vs "
                        + Integer.toHexString(s.codewords[i]);
            }
        }

        // ---- ⑨ 掩码罚分最优 + 罚分性质 ----
        for (Symbol s : roundtrips) {
            int chosen = penaltyScore(s.dark);
            assert chosen >= 0 : "罚分非负";
            for (int m = 0; m < 8; m++) {
                boolean[][] cand = placeData(reserveFunction(s.version, s.size), s.size, s.codewords, m);
                drawFunction(cand, s.size, s.version);
                writeFormat(cand, s.size, formatBits(s.level, m));
                if (s.version >= 7) writeVersion(cand, s.size, versionBits(s.version));
                assert penaltyScore(cand) >= chosen : "所选掩码 " + s.mask + " 罚分应最小";
            }
        }
        int[] penaltyLine = {1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 1, 0, 1, 1, 1, 0, 1, 0, 0, 0, 0};
        int pen = linePenalty(penaltyLine);
        assert pen == 84 : "罚分手算锚（run6→4 + 窗 00001011101@6 + 10111010000@10→80）, got " + pen;

        // ---- ⑩ 组件 API + 渲染烟雾（双主题） ----
        AstQrCode qr = new AstQrCode("SMOKE-01");
        assert "SMOKE-01".equals(qr.getText()) : "getText";
        assert qr.getEcLevel() == EcLevel.M && qr.getVersion() == 1 : "默认 M/v1";
        int modules = qr.getModuleCount();
        Dimension pref = qr.getPreferredSize();
        assert pref.width == (modules + 8) * 4 && pref.height == pref.width
                : "首选尺寸公式 (n+2×静区)×模块像素, got " + pref.width;
        qr.setModuleWidth(6);
        assert qr.getPreferredSize().width == (modules + 8) * 6 : "模块像素联动";
        threw = false;
        try { qr.setModuleWidth(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "模块像素越界 IAE";
        threw = false;
        try { qr.setEcLevel(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null 档 IAE";
        qr.setEcLevel(EcLevel.H);
        assert qr.getEcLevel() == EcLevel.H : "换档";
        qr.setText("https://mes.example.com/lot/LOT-2609-118");
        assert qr.getText().endsWith("118") : "换码";
        String savedTheme = ThemeManager.getCurrent().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                AstQrCode probe = new AstQrCode("SMOKE-01");
                probe.setSize(probe.getPreferredSize());
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(
                        probe.getWidth(), probe.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = bi.createGraphics();
                try { probe.paint(g); } finally { g.dispose(); }
                java.awt.Color ink = ThemeManager.getCurrent().getTextPrimary();
                int darkPx = 0;
                for (int y = 0; y < bi.getHeight(); y++) {
                    for (int x = 0; x < bi.getWidth(); x++) {
                        int px = bi.getRGB(x, y);
                        if (Math.abs(((px >> 16) & 0xFF) - ink.getRed()) < 12
                                && Math.abs(((px >> 8) & 0xFF) - ink.getGreen()) < 12
                                && Math.abs((px & 0xFF) - ink.getBlue()) < 12) darkPx++;
                    }
                }
                assert darkPx > 200 : tn + " 暗模块像素应显著存在, got " + darkPx;
                int quiet = 0;
                for (int y = 0; y < Math.min(12, bi.getHeight()); y++) {
                    for (int x = 0; x < 12; x++) {
                        if (((bi.getRGB(x, y) >>> 24) & 0xFF) == 0) quiet++;
                    }
                }
                assert quiet == 12 * Math.min(12, bi.getHeight()) : tn + " 左上静区应全空白";
            }
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        // ---- ⑪ PNG 导出（批四十一）：白底深码 + 回读像素 ----
        try {
            java.io.File png = java.io.File.createTempFile("swe-qr", ".png");
            png.deleteOnExit();
            AstQrCode ex = new AstQrCode("PNG-01");
            ex.exportPng(png);
            java.awt.image.BufferedImage back = javax.imageio.ImageIO.read(png);
            assert back != null && back.getWidth() > 50 : "PNG 回读尺寸";
            assert back.getRGB(2, 2) == java.awt.Color.WHITE.getRGB() : "白底（静区）";
            int dark = new java.awt.Color(0x30, 0x31, 0x33).getRGB();
            int cornerPx = QUIET_MODULES * ex.getModuleWidth() + 1;
            assert back.getRGB(cornerPx, cornerPx) == dark : "左上寻像外环暗模块（角部）";
            assert back.getRGB(back.getWidth() - 1, 0) == java.awt.Color.WHITE.getRGB()
                    || back.getRGB(back.getWidth() - 1, back.getHeight() - 1) == java.awt.Color.WHITE.getRGB()
                    : "右上角静区留白";
            boolean threwPng = false;
            try { ex.exportPng(null); } catch (IllegalArgumentException e) { threwPng = true; }
            assert threwPng : "null 文件应 IAE";
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        // ---- ⑫ W11 导出族钉：toImage 离屏渲染免临时文件 + canEncode 边界（含超容量） ----
        try {
            AstQrCode qrW11 = new AstQrCode("W11-001");
            java.awt.image.BufferedImage img = qrW11.toImage();
            assert img != null && img.getWidth() > 0 && img.getHeight() > 0 : "toImage 非空尺寸";
            java.awt.image.BufferedImage scaled = qrW11.toImage(2);
            assert scaled.getWidth() == img.getWidth() * 2 && scaled.getHeight() == img.getHeight() * 2
                    : "scale 倍数";
            boolean threwScale = false;
            try { qrW11.toImage(0); } catch (IllegalArgumentException e) { threwScale = true; }
            assert threwScale : "toImage(scale<1) 应 IAE";
            assert AstQrCode.canEncode("W11-001") : "合法内容可编码";
            assert !AstQrCode.canEncode("") && !AstQrCode.canEncode(null)
                    : "空/null 不可编码（false 不抛）";
            StringBuilder hugeW11 = new StringBuilder();
            for (int i = 0; i < 3000; i++) hugeW11.append('汉');
            assert !AstQrCode.canEncode(hugeW11.toString())
                    : "超容量（9000 UTF-8 字节 > v40-L 2953）不可编码（false 不抛）";
            // toImage 与 exportPng 同像素（打印口径同一离屏段）
            java.io.File png12 = java.io.File.createTempFile("swe-qr-w11", ".png");
            png12.deleteOnExit();
            qrW11.exportPng(png12);
            java.awt.image.BufferedImage fromPng = javax.imageio.ImageIO.read(png12);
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
        // ---- ⑬ W16-T4 requiredVersion：EC 入签名（版本容量依赖 EC+mode）+ 与 encode 同版 ----
        {
            String[] corpus13 = {"HELLO", "LOT-2609-118", "abcdefghij1234!", big.toString(),
                    huge.toString(), "0123456789", digits.toString(), "批次-2609"};
            for (String c : corpus13) {
                for (int lv = 0; lv < 4; lv++) {
                    int rv = AstQrCode.requiredVersion(c, lv);
                    int encVer = -1;
                    boolean encodable = true;
                    try { encVer = encode(c, EcLevel.values()[lv]).version; }
                    catch (IllegalArgumentException ex) { encodable = false; }
                    if (encodable) {
                        assert rv == encVer : "requiredVersion 应与 encode 同版本, got " + rv
                                + " exp " + encVer + " (len=" + c.length() + " lv=" + lv + ")";
                    } else {
                        assert rv == -1 : "超容量应 -1 不抛, got " + rv
                                + " (len=" + c.length() + " lv=" + lv + ")";
                    }
                }
            }
            // EC 口径差钉：v40-L 满载 2953B —— L 档恰容（v40）/ M 档超 v40-M(2331) → -1 /
            // canEncode 恒以最宽 L 档判定 → true（同内容两口径可不同——javadoc 写死）
            assert AstQrCode.requiredVersion(huge.toString(), 0) == 40
                    : "L 档 2953B → v40 满载";
            assert AstQrCode.requiredVersion(huge.toString(), 1) == -1
                    : "M 档 2953B 超 v40-M(2331) → -1";
            assert AstQrCode.canEncode(huge.toString())
                    : "canEncode 恒 L 口径（2953B 可编码）——与 requiredVersion(·,1)=-1 口径差写死";
            // EC 入签名单调性：280B L 档 = v11（v10-L 容 271 恰不容）；M 档容量更紧 → 版本不早于 L 档
            StringBuilder b280 = new StringBuilder();
            for (int i = 0; i < 280; i++) b280.append('x');
            assert AstQrCode.requiredVersion(b280.toString(), 0) == 11
                    : "L 档 280B → v11（v10-L 容 271 恰不容）";
            assert AstQrCode.requiredVersion(b280.toString(), 1) >= 11
                    : "M 档容量紧于 L 档 → 所需版本不早于 L 档, got "
                    + AstQrCode.requiredVersion(b280.toString(), 1);
            assert AstQrCode.canEncode(b280.toString()) : "280B 恒可编码（canEncode L 口径）";
            assert AstQrCode.requiredVersion("0123456789", 3) == 1 : "纯数字 10 位 H 档 → v1-H（v1-H 数字容 17）";
            // IAE：null/空 content、ecLevel 越界（ordinal 0..3 之外）
            threw = false;
            try { AstQrCode.requiredVersion(null, 0); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "null content 应 IAE";
            threw = false;
            try { AstQrCode.requiredVersion("", 0); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "空 content 应 IAE";
            threw = false;
            try { AstQrCode.requiredVersion("x", 4); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "ecLevel 越上界应 IAE";
            threw = false;
            try { AstQrCode.requiredVersion("x", -1); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "ecLevel 负数应 IAE";
        }
        assert "SMOKE-01".equals(new AstQrCode("SMOKE-01")
                .getAccessibleContext().getAccessibleName()) : "AccessibleName = 码文本";
    }

    /** 格式信息拷贝 1 回读（左上，位序与 writeFormat 对偶）。 */
    static int readFormatCopy1(boolean[][] dark) {
        int fmt = 0;
        for (int i = 0; i < 15; i++) {
            boolean b;
            if (i <= 5) b = dark[8][i];
            else if (i == 6) b = dark[8][7];
            else if (i == 7) b = dark[8][8];
            else if (i == 8) b = dark[7][8];
            else b = dark[14 - i][8];
            if (b) fmt |= 1 << i;
        }
        return fmt;
    }

    /** 格式信息拷贝 2 回读（右下带）。 */
    static int readFormatCopy2(boolean[][] dark, int size) {
        int fmt = 0;
        for (int i = 0; i < 15; i++) {
            boolean b = i <= 6 ? dark[size - 1 - i][8] : dark[8][size - 15 + i];
            if (b) fmt |= 1 << i;
        }
        return fmt;
    }

    /** 版本信息右上块回读。 */
    static int readVersionCopy1(boolean[][] dark, int size) {
        int v = 0;
        for (int i = 0; i < 18; i++) {
            if (dark[i / 3][size - 11 + i % 3]) v |= 1 << i;
        }
        return v;
    }

    /** 版本信息左下块回读。 */
    static int readVersionCopy2(boolean[][] dark, int size) {
        int v = 0;
        for (int i = 0; i < 18; i++) {
            if (dark[size - 11 + i % 3][i / 3]) v |= 1 << i;
        }
        return v;
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstQrCode host = new AstQrCode("SELF-CHECK");
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
        System.exit(0);   // 含渲染烟雾的重量级自检显式退出——库内既定口径
    }
}
