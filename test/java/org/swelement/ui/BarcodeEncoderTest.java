package org.swelement.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 批三十 JUnit：AstBarcode Code 128-B 编码器纯函数层（与 selfCheck 同源锚的快速回归——
 * 无 EDT 无窗口，任意 runner 可跑）。selfCheck 保留重量级渲染烟雾，本层覆盖编码契约。
 */
public class BarcodeEncoderTest {

    /** "ABC" 全序列手算锚：(104+33+68+105) mod 103 = 1。 */
    @Test
    public void encodeAbcFullSequence() {
        List<Integer> abc = AstBarcode.encode("ABC");
        assertEquals(Arrays.asList(104, 33, 34, 35, 1, 106), abc);
    }

    /** "1234" 校验锚：(104+17+36+57+80) mod 103 = 88。 */
    @Test
    public void encodeDigitsChecksum() {
        List<Integer> d = AstBarcode.encode("1234");
        assertEquals(88, (int) d.get(5));
        assertEquals(106, (int) d.get(6));
    }

    /** 控制字符经 ShiftA（ASCII+64 → A 集值）。 */
    @Test
    public void encodeShiftAChannel() {
        List<Integer> ctrl = AstBarcode.encode("A\u0001B");
        assertEquals(98, (int) ctrl.get(2));   // ShiftA
        assertEquals(65, (int) ctrl.get(3));   // SOH → 1+64
    }

    /** IAE 家族：null / 空 / 非 ASCII。 */
    @Test
    public void encodeIaeFamily() {
        assertIae(null);
        assertIae("");
        assertIae("中文");
        assertIae("欧元\u20AC");
    }

    /** 校验位恒在 0..102（多样本）。 */
    @Test
    public void checksumDomain() {
        for (String s : new String[]{"A", "LOT-2609-118", "sn 001", "~!@#$%^&*()", "0123456789"}) {
            List<Integer> enc = AstBarcode.encode(s);
            int check = enc.get(enc.size() - 2);
            assertTrue("check in 0..102: " + s, check >= 0 && check <= 102);
        }
    }

    /** 符号表结构：106 项、11 模块、6 元素、宽 1..4、条宽和偶 / 空宽和奇、起条终空。 */
    @Test
    public void patternTableStructure() {
        assertEquals(106, AstBarcode.PATTERNS.length);
        for (int i = 0; i < AstBarcode.PATTERNS.length; i++) {
            String p = AstBarcode.PATTERNS[i];
            assertEquals("len " + i, 11, p.length());
            assertEquals("start " + i, '1', p.charAt(0));
            assertEquals("end " + i, '0', p.charAt(10));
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
            assertEquals("runs " + i, 6, runs);
            assertTrue("widest " + i, widest <= 4);
            assertEquals("bar-even " + i, 0, barSum % 2);
            assertEquals("space-odd " + i, 1, spaceSum % 2);
        }
    }

    /** 表防腐锚：'A'/'0'/StartA/B/C/Stop 图案字面量。 */
    @Test
    public void patternAnchors() {
        assertEquals("10100011000", AstBarcode.PATTERNS[33]);   // 'A'
        assertEquals("10011101100", AstBarcode.PATTERNS[16]);   // '0'
        assertEquals("11010000100", AstBarcode.PATTERNS[103]);  // Start A
        assertEquals("11010010000", AstBarcode.PATTERNS[104]);  // Start B
        assertEquals("11010011100", AstBarcode.PATTERNS[105]);  // Start C
        assertEquals("1100011101011", AstBarcode.patternOf(106));   // Stop 13 模块
    }

    /** 全表无重复（腐蚀漂移守卫——初版表正是重复+漂移缺陷）。 */
    @Test
    public void patternTableNoDuplicates() {
        Set<String> seen = new HashSet<String>(Arrays.asList(AstBarcode.PATTERNS));
        assertEquals(106, seen.size());
    }

    /** patternOf 越界 IAE。 */
    @Test
    public void patternOfBounds() {
        assertEquals("11011001100", AstBarcode.patternOf(0));
        try {
            AstBarcode.patternOf(107);
            fail("107 out of range");
        } catch (IllegalArgumentException expected) { }
        try {
            AstBarcode.patternOf(-1);
            fail("-1 out of range");
        } catch (IllegalArgumentException expected) { }
    }

    private static void assertIae(String s) {
        try {
            AstBarcode.encode(s);
            fail("expected IAE for: " + s);
        } catch (IllegalArgumentException expected) { }
    }
}
