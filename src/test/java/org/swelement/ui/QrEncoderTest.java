package org.swelement.ui;

import static org.junit.Assert.assertEquals;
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

    /** 块表三重不变量：Σ块总 = 总码字、两组 EC 相等、数据/EC 为正（10 版本 × 4 档）。 */
    @Test
    public void blockTableInvariants() {
        for (int v = 1; v <= 10; v++) {
            for (AstQrCode.EcLevel lv : AstQrCode.EcLevel.values()) {
                int[] s = AstQrCode.BLOCKS[v - 1][lv.ordinal()];
                assertEquals("total v" + v + " " + lv,
                        AstQrCode.TOTAL_CODEWORDS[v - 1], s[0] * s[1] + s[3] * s[4]);
                if (s[3] > 0) {
                    assertEquals("ec-equal v" + v + " " + lv, s[1] - s[2], s[4] - s[5]);
                }
                assertTrue(s[2] > 0 && s[1] - s[2] > 0);
            }
        }
    }

    /** 字节容量外锚（L/M 两行 × v1..v10）。 */
    @Test
    public void byteCapacityAnchors() {
        int[] capL = {17, 32, 53, 78, 106, 134, 154, 192, 230, 271};
        int[] capM = {14, 26, 42, 62, 84, 106, 122, 152, 180, 213};
        for (int v = 1; v <= 10; v++) {
            assertEquals("L v" + v, capL[v - 1], AstQrCode.byteCapacity(v, AstQrCode.EcLevel.L));
            assertEquals("M v" + v, capM[v - 1], AstQrCode.byteCapacity(v, AstQrCode.EcLevel.M));
        }
    }

    /** 版本自选：5B→v1-M / 12B→v1-M / 15B→v2-M（v1-M=14 恰不容）/ 271B→v10-L 满载。 */
    @Test
    public void versionAutoSelect() {
        assertEquals(1, AstQrCode.encode("HELLO", AstQrCode.EcLevel.M).version);
        assertEquals(1, AstQrCode.encode("LOT-2609-118", AstQrCode.EcLevel.M).version);
        assertEquals(2, AstQrCode.encode("123456789012345", AstQrCode.EcLevel.M).version);
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 271; i++) big.append('x');
        assertEquals(10, AstQrCode.encode(big.toString(), AstQrCode.EcLevel.L).version);
        try {
            AstQrCode.encode(big.toString() + "x", AstQrCode.EcLevel.L);
            fail("272 bytes should exceed v10-L");
        } catch (IllegalArgumentException expected) { }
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
    }

    /** 几何容量不变量：非保留模块数 − 8×总码字 = 剩余位（v1..v10 逐版本）。 */
    @Test
    public void geometryCapacityInvariant() {
        for (int v = 1; v <= 10; v++) {
            int size = 17 + 4 * v;
            boolean[][] reserved = AstQrCode.reserveFunction(v, size);
            int capacity = size * size - AstQrCode.countReserved(reserved);
            assertEquals("remainder v" + v,
                    AstQrCode.REMAINDER_BITS[v - 1], capacity - 8 * AstQrCode.TOTAL_CODEWORDS[v - 1]);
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
