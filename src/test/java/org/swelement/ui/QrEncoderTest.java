package org.swelement.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * 批三十 JUnit：AstQrCode QR Model 2 编码管线纯函数层（与 selfCheck 同源锚的快速回归——
 * encode 返回的 Symbol 连模块矩阵都是纯数据，无 EDT 无 AWT 依赖，任意 runner 可跑）。
 */
public class QrEncoderTest {

    // ==================== GF(256) / RS ====================

    /** 本原多项式 0x11D 锚：α^8 = 0x1D、α^255 = 1、log/exp 互逆。 */
    @Test
    public void gfAnchors() {
        assertEquals(1, AstQrCode.GF_EXP[0]);
        assertEquals(2, AstQrCode.GF_EXP[1]);
        assertEquals(0x1D, AstQrCode.GF_EXP[8]);
        assertEquals(1, AstQrCode.GF_EXP[255]);
        for (int v = 1; v < 256; v += 37) {
            assertEquals(v, AstQrCode.GF_EXP[AstQrCode.GF_LOG[v]]);
        }
        assertEquals(0, AstQrCode.gfMul(0, 7));
        assertEquals(1, AstQrCode.gfMul(1, 1));
    }

    /** Thonky 名向量："01234567" v1-M 数据 → EC。 */
    @Test
    public void rsThonkyVector() {
        int[] data = {0x10, 0x20, 0x0C, 0x56, 0x61, 0x80,
                0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11};
        int[] expect = {0xA5, 0x24, 0xD4, 0xC1, 0xED, 0x36, 0xC7, 0x87, 0x2C, 0x55};
        int[] ec = AstQrCode.rsEncode(data, 10);
        for (int i = 0; i < 10; i++) {
            assertEquals("ec " + i, expect[i], ec[i]);
        }
    }

    /** RS 伴随式零性质（生成多项式根性质——数学自证）。 */
    @Test
    public void rsSyndromeZero() {
        int[][] inputs = {
                {0x11, 0x22, 0x33},
                {0x10, 0x20, 0x0C, 0x56, 0x61, 0x80},
                {0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C}};
        int[] ecLens = {7, 10, 26};
        for (int t = 0; t < inputs.length; t++) {
            int[] data = inputs[t];
            int ecLen = ecLens[t];
            int[] full = new int[data.length + ecLen];
            System.arraycopy(data, 0, full, 0, data.length);
            System.arraycopy(AstQrCode.rsEncode(data, ecLen), 0, full, data.length, ecLen);
            for (int i = 0; i < ecLen; i++) {
                int eval = 0;
                for (int c : full) eval = AstQrCode.gfMul(eval, AstQrCode.GF_EXP[i]) ^ c;
                assertEquals("S_" + i, 0, eval);
            }
        }
    }

    // ==================== 块表与容量 ====================

    /** 块参数推导不变量（v1..v40 × 4 档）：Σ(短块总)+Σ(长块总) = 总码字、短块在前、数据/EC 为正。 */
    @Test
    public void blockTableInvariants() {
        for (int v = 1; v <= 40; v++) {
            for (AstQrCode.EcLevel lv : AstQrCode.EcLevel.values()) {
                int ecc = AstQrCode.ECC_PER_BLOCK[lv.ordinal()][v - 1];
                int cnt = AstQrCode.BLOCK_COUNT[lv.ordinal()][v - 1];
                int total = AstQrCode.rawModules(v) / 8;
                int nShort = cnt - total % cnt;
                int shortLen = total / cnt - ecc;
                assertTrue("positive v" + v + " " + lv, ecc > 0 && cnt > 0 && shortLen > 0);
                assertTrue("nShort range v" + v + " " + lv, nShort >= 0 && nShort <= cnt);
                assertEquals("sum v" + v + " " + lv, total,
                        nShort * (shortLen + ecc) + (cnt - nShort) * (shortLen + 1 + ecc));
                assertEquals("dataCodewords v" + v + " " + lv, total - ecc * cnt,
                        AstQrCode.dataCodewords(v, lv));
            }
        }
    }

    /** 数据区模块闭式锚：v10=2768、v11=3232、v27=14628、v40=29648 + 剩余位段界。 */
    @Test
    public void rawModulesAnchors() {
        assertEquals(2768, AstQrCode.rawModules(10));
        assertEquals(3232, AstQrCode.rawModules(11));
        assertEquals(14628, AstQrCode.rawModules(27));
        assertEquals(29648, AstQrCode.rawModules(40));
        for (int v = 1; v <= 10; v++) {
            assertEquals("total anchor v" + v,
                    AstQrCode.TOTAL_CODEWORDS[v - 1], AstQrCode.rawModules(v) / 8);
            assertEquals("remainder anchor v" + v,
                    AstQrCode.REMAINDER_BITS[v - 1], AstQrCode.rawModules(v) % 8);
        }
        assertEquals(3, AstQrCode.rawModules(14) % 8);
        assertEquals(4, AstQrCode.rawModules(21) % 8);
        assertEquals(3, AstQrCode.rawModules(28) % 8);
        assertEquals(0, AstQrCode.rawModules(35) % 8);
        assertEquals(0, AstQrCode.rawModules(40) % 8);
    }

    /** 短/长块整分锚：v9-H 数据 100（=4×12+4×13，批六十一纠偏行）与 v13-M 数据 334（=8×37+38）。 */
    @Test
    public void blockSplitAnchors() {
        assertEquals(100, AstQrCode.dataCodewords(9, AstQrCode.EcLevel.H));
        assertEquals(292 - 24 * 8, AstQrCode.dataCodewords(9, AstQrCode.EcLevel.H));
        assertEquals(334, AstQrCode.dataCodewords(13, AstQrCode.EcLevel.M));
        assertEquals(532 - 22 * 9, AstQrCode.dataCodewords(13, AstQrCode.EcLevel.M));
    }

    /** 字节容量外锚（四档行 × v1..v10 手表 + v11/v13/v25/v40 行锚）+ 严格单调性。 */
    @Test
    public void byteCapacityAnchors() {
        int[] capL = {17, 32, 53, 78, 106, 134, 154, 192, 230, 271};
        int[] capM = {14, 26, 42, 62, 84, 106, 122, 152, 180, 213};
        int[] capQ = {11, 20, 32, 46, 60, 74, 86, 108, 130, 151};
        int[] capH = {7, 14, 24, 34, 44, 58, 64, 84, 98, 119};
        for (int v = 1; v <= 10; v++) {
            assertEquals("L v" + v, capL[v - 1], AstQrCode.byteCapacity(v, AstQrCode.EcLevel.L));
            assertEquals("M v" + v, capM[v - 1], AstQrCode.byteCapacity(v, AstQrCode.EcLevel.M));
            assertEquals("Q v" + v, capQ[v - 1], AstQrCode.byteCapacity(v, AstQrCode.EcLevel.Q));
            assertEquals("H v" + v, capH[v - 1], AstQrCode.byteCapacity(v, AstQrCode.EcLevel.H));
        }
        assertEquals(321, AstQrCode.byteCapacity(11, AstQrCode.EcLevel.L));
        assertEquals(251, AstQrCode.byteCapacity(11, AstQrCode.EcLevel.M));
        assertEquals(177, AstQrCode.byteCapacity(11, AstQrCode.EcLevel.Q));
        assertEquals(137, AstQrCode.byteCapacity(11, AstQrCode.EcLevel.H));
        assertEquals(331, AstQrCode.byteCapacity(13, AstQrCode.EcLevel.M));
        assertEquals(1273, AstQrCode.byteCapacity(25, AstQrCode.EcLevel.L));
        assertEquals(2953, AstQrCode.byteCapacity(40, AstQrCode.EcLevel.L));
        assertEquals(2331, AstQrCode.byteCapacity(40, AstQrCode.EcLevel.M));
        assertEquals(1663, AstQrCode.byteCapacity(40, AstQrCode.EcLevel.Q));
        assertEquals(1273, AstQrCode.byteCapacity(40, AstQrCode.EcLevel.H));
        for (int v = 2; v <= 40; v++) {
            for (AstQrCode.EcLevel lv : AstQrCode.EcLevel.values()) {
                assertTrue("monotonic " + lv + " v" + v,
                        AstQrCode.byteCapacity(v, lv) > AstQrCode.byteCapacity(v - 1, lv));
            }
        }
    }

    /** 版本自选：5B→v1-M / 15B→v2-M / 271B→v10-L 满载 / 272B→v11-L / 2953B→v40-L 顶点。 */
    @Test
    public void versionAutoSelect() {
        assertEquals(1, AstQrCode.encode("HELLO", AstQrCode.EcLevel.M).version);
        assertEquals(1, AstQrCode.encode("LOT-2609-118", AstQrCode.EcLevel.M).version);
        assertEquals(1, AstQrCode.encode("123456789012345", AstQrCode.EcLevel.M).version);  // 数字模式容 34
        assertEquals(2, AstQrCode.encode("abcdefghij1234!", AstQrCode.EcLevel.M).version);
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 271; i++) big.append('x');
        assertEquals(10, AstQrCode.encode(big.toString(), AstQrCode.EcLevel.L).version);
        assertEquals(11, AstQrCode.encode(big.toString() + "x", AstQrCode.EcLevel.L).version);
        AstQrCode.Symbol s40 = AstQrCode.encode(repeat('x', 2953), AstQrCode.EcLevel.L);
        assertEquals(40, s40.version);
        assertEquals(177, s40.size);
        assertEquals(3706, s40.codewords.length);
        try {
            AstQrCode.encode(repeat('x', 2954), AstQrCode.EcLevel.L);
            fail("2954 bytes should exceed v40-L");
        } catch (IllegalArgumentException expected) { }
    }

    // ==================== 三模式自选（批六十二） ====================

    /** 模式判定与编码值锚：数字 / 45 字符集（大小写敏感）/ 中文；字符值 0/9/A/Z/空格/冒号。 */
    @Test
    public void modeClassification() {
        assertTrue(AstQrCode.isNumeric("0123456789"));
        assertFalse(AstQrCode.isNumeric("123a"));
        assertFalse(AstQrCode.isNumeric(""));
        assertTrue(AstQrCode.isAlphanumeric("HELLO WORLD 09 $%*+-./:"));
        assertFalse(AstQrCode.isAlphanumeric("hello"));
        assertFalse(AstQrCode.isAlphanumeric("批次"));
        assertEquals(0, AstQrCode.alnumCode('0'));
        assertEquals(9, AstQrCode.alnumCode('9'));
        assertEquals(10, AstQrCode.alnumCode('A'));
        assertEquals(35, AstQrCode.alnumCode('Z'));
        assertEquals(36, AstQrCode.alnumCode(' '));
        assertEquals(44, AstQrCode.alnumCode(':'));
        try {
            AstQrCode.alnumCode('a');
            fail("lowercase should not be in alnum charset");
        } catch (IllegalArgumentException expected) { }
    }

    /** 模式位长锚：数字 3→10/2→7/1→4 位，字母数字 2→11/1→6 位；计数位宽 v9/v10 边界。 */
    @Test
    public void modePayloadBits() {
        assertEquals(20, AstQrCode.numericPayloadBits("123456"));
        assertEquals(10, AstQrCode.numericPayloadBits("123"));
        assertEquals(7, AstQrCode.numericPayloadBits("12"));
        assertEquals(4, AstQrCode.numericPayloadBits("1"));
        assertEquals(0, AstQrCode.numericPayloadBits(""));
        assertEquals(11, AstQrCode.alnumPayloadBits("AB"));
        assertEquals(6, AstQrCode.alnumPayloadBits("A"));
        assertEquals(10, AstQrCode.countBits(9, AstQrCode.MODE_NUMERIC));
        assertEquals(12, AstQrCode.countBits(10, AstQrCode.MODE_NUMERIC));
        assertEquals(9, AstQrCode.countBits(9, AstQrCode.MODE_ALNUM));
        assertEquals(13, AstQrCode.countBits(10, AstQrCode.MODE_ALNUM));
        assertEquals(8, AstQrCode.countBits(9, AstQrCode.MODE_BYTE));
        assertEquals(16, AstQrCode.countBits(10, AstQrCode.MODE_BYTE));
        StringBuilder nb = new StringBuilder();
        AstQrCode.appendNumericBits(nb, "123456");
        assertEquals("0001111011" + "0111001000", nb.toString());  // 123=0001111011、456=0111001000
        StringBuilder ab = new StringBuilder();
        AstQrCode.appendAlnumBits(ab, "AB");
        assertEquals(Integer.toBinaryString(10 * 45 + 11), Integer.toBinaryString(
                Integer.parseInt(ab.toString(), 2)));
        assertEquals(11, ab.length());
    }

    /** 数字 / 字母数字容量行锚：v1 四档 41/34/27/17 与 25/20/16/10、v40 行 7089/5596/3993/3057
     *  与 4296/3391/2420/1852；四档 × v1..v40 严格单调。 */
    @Test
    public void modeCapacityAnchors() {
        int[] num1 = {41, 34, 27, 17};
        int[] aln1 = {25, 20, 16, 10};
        for (AstQrCode.EcLevel lv : AstQrCode.EcLevel.values()) {
            assertEquals("num v1 " + lv, num1[lv.ordinal()],
                    AstQrCode.numericCapacity(1, lv));
            assertEquals("aln v1 " + lv, aln1[lv.ordinal()],
                    AstQrCode.alnumCapacity(1, lv));
        }
        assertEquals(7089, AstQrCode.numericCapacity(40, AstQrCode.EcLevel.L));
        assertEquals(5596, AstQrCode.numericCapacity(40, AstQrCode.EcLevel.M));
        assertEquals(3993, AstQrCode.numericCapacity(40, AstQrCode.EcLevel.Q));
        assertEquals(3057, AstQrCode.numericCapacity(40, AstQrCode.EcLevel.H));
        assertEquals(4296, AstQrCode.alnumCapacity(40, AstQrCode.EcLevel.L));
        assertEquals(3391, AstQrCode.alnumCapacity(40, AstQrCode.EcLevel.M));
        assertEquals(2420, AstQrCode.alnumCapacity(40, AstQrCode.EcLevel.Q));
        assertEquals(1852, AstQrCode.alnumCapacity(40, AstQrCode.EcLevel.H));
        for (int v = 2; v <= 40; v++) {
            for (AstQrCode.EcLevel lv : AstQrCode.EcLevel.values()) {
                assertTrue("num monotonic " + lv + " v" + v,
                        AstQrCode.numericCapacity(v, lv) > AstQrCode.numericCapacity(v - 1, lv));
                assertTrue("aln monotonic " + lv + " v" + v,
                        AstQrCode.alnumCapacity(v, lv) > AstQrCode.alnumCapacity(v - 1, lv));
            }
        }
    }

    /** 模式自选：纯数字→数字（v1-M 34 满载 / 35 跃 v2）、45 字符集→字母数字、中文→字节；
     *  数字模式容量优势（同一版本容 2.75× 字符）。 */
    @Test
    public void modeAutoSelect() {
        AstQrCode.Symbol num = AstQrCode.encode("0123456789", AstQrCode.EcLevel.M);
        assertEquals(AstQrCode.MODE_NUMERIC, num.mode);
        assertEquals(1, num.version);
        AstQrCode.Symbol aln = AstQrCode.encode("HELLO WORLD 09", AstQrCode.EcLevel.M);
        assertEquals(AstQrCode.MODE_ALNUM, aln.mode);
        assertEquals(1, aln.version);
        assertEquals(AstQrCode.MODE_BYTE, AstQrCode.encode("批次-2609", AstQrCode.EcLevel.M).mode);
        assertEquals(1, AstQrCode.encode(repeat('7', 34), AstQrCode.EcLevel.M).version);
        assertEquals(2, AstQrCode.encode(repeat('7', 35), AstQrCode.EcLevel.M).version);
        // 容量优势锚：v1-L 数字 41 vs 字节 17（2.41×）；v10-L 数字 271×2.75≈649 vs 271
        assertEquals(41, AstQrCode.numericCapacity(1, AstQrCode.EcLevel.L));
        assertEquals(17, AstQrCode.byteCapacity(1, AstQrCode.EcLevel.L));
    }

    // ==================== BCH / 几何 / 布码 ====================

    /** BCH 锚与性质：M/0 = 0x5412、v7 = 0x07C94、32 组合格式余式性质。 */
    @Test
    public void bchAnchorsAndProperty() {
        assertEquals(0x5412, AstQrCode.formatBits(AstQrCode.EcLevel.M, 0));
        assertEquals(0x07C94, AstQrCode.versionBits(7));
        for (AstQrCode.EcLevel lv : AstQrCode.EcLevel.values()) {
            for (int m = 0; m < 8; m++) {
                int fmt = AstQrCode.formatBits(lv, m) ^ 0x5412;
                int data = fmt >>> 10;
                int rem = fmt & 0x3FF;
                int chk = data;
                for (int i = 0; i < 10; i++) chk = (chk << 1) ^ ((chk >>> 9) * 0x537);
                assertEquals("bch " + lv + "/" + m, rem, chk & 0x3FF);
                assertEquals("data " + lv + "/" + m, lv.formatBits, data >>> 3);
                assertEquals("mask " + lv + "/" + m, m, data & 7);
            }
        }
    }

    /** 对齐中心规则锚（v1 无 / v2 [6,18] / v8 [6,24,42] / v10 [6,28,50]）。 */
    @Test
    public void alignmentCenters() {
        assertEquals(0, AstQrCode.alignmentCenters(1).length);
        assertArrayEquals(new int[]{6, 18}, AstQrCode.alignmentCenters(2));
        assertArrayEquals(new int[]{6, 24, 42}, AstQrCode.alignmentCenters(8));
        assertArrayEquals(new int[]{6, 28, 50}, AstQrCode.alignmentCenters(10));
        assertArrayEquals(new int[]{6, 26, 50, 74}, AstQrCode.alignmentCenters(16));
        assertArrayEquals(new int[]{6, 30, 58, 86, 114, 142, 170}, AstQrCode.alignmentCenters(40));
    }

    /** 几何容量不变量：矩阵清点非保留模块数 − 8×⌊raw/8⌋ = 剩余位（v1..v40 逐版本交叉验证）。 */
    @Test
    public void geometryCapacityInvariant() {
        for (int v = 1; v <= 40; v++) {
            int size = 17 + 4 * v;
            boolean[][] reserved = AstQrCode.reserveFunction(v, size);
            int capacity = size * size - AstQrCode.countReserved(reserved);
            assertEquals("remainder v" + v,
                    AstQrCode.rawModules(v) % 8, capacity - 8 * (AstQrCode.rawModules(v) / 8));
        }
    }

    /** 布码回读往返：之字形 + 反掩码 == 原码字流（4 符号样本）。 */
    @Test
    public void placementRoundtrip() {
        AstQrCode.Symbol[] samples = {
                AstQrCode.encode("LOT-2609-118", AstQrCode.EcLevel.M),
                AstQrCode.encode("SN-20261007-001", AstQrCode.EcLevel.H),
                AstQrCode.encode("批次-2609 中文混合 UTF-8", AstQrCode.EcLevel.Q),
                AstQrCode.encode(repeat('x', 160), AstQrCode.EcLevel.L)};
        for (AstQrCode.Symbol s : samples) {
            boolean[][] reserved = AstQrCode.reserveFunction(s.version, s.size);
            List<Integer> back = new ArrayList<Integer>();
            int bitIdx = 0, curByte = 0;
            boolean upward = true;
            for (int right = s.size - 1; right >= 1; right -= 2) {
                if (right == 6) right--;
                for (int vert = 0; vert < s.size; vert++) {
                    int row = upward ? s.size - 1 - vert : vert;
                    for (int j = 0; j < 2; j++) {
                        int col = right - j;
                        if (reserved[row][col]) continue;
                        boolean bit = s.dark[row][col] ^ AstQrCode.maskBit(s.mask, row, col);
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
            assertEquals("count v" + s.version, s.codewords.length, back.size());
            for (int i = 0; i < back.size(); i++) {
                assertEquals("cw " + i, s.codewords[i], (int) back.get(i));
            }
        }
    }

    /** 罚分手算锚 + 掩码择优。 */
    @Test
    public void penaltyAnchorAndMaskOptimality() {
        int[] line = {1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 1, 0, 1, 1, 1, 0, 1, 0, 0, 0, 0};
        assertEquals(84, AstQrCode.linePenalty(line));
        AstQrCode.Symbol s = AstQrCode.encode("SMOKE", AstQrCode.EcLevel.M);
        int chosen = AstQrCode.penaltyScore(s.dark);
        assertTrue(chosen >= 0);
        for (int m = 0; m < 8; m++) {
            boolean[][] cand = AstQrCode.placeData(
                    AstQrCode.reserveFunction(s.version, s.size), s.size, s.codewords, m);
            AstQrCode.drawFunction(cand, s.size, s.version);
            AstQrCode.writeFormat(cand, s.size, AstQrCode.formatBits(s.level, m));
            if (s.version >= 7) AstQrCode.writeVersion(cand, s.size, AstQrCode.versionBits(s.version));
            assertTrue("mask " + m, AstQrCode.penaltyScore(cand) >= chosen);
        }
    }

    private static String repeat(char c, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append(c);
        return sb.toString();
    }

    private static void assertArrayEquals(int[] expected, int[] actual) {
        assertEquals(expected.length, actual.length);
        for (int i = 0; i < expected.length; i++) assertEquals(i + "", expected[i], actual[i]);
    }
}
